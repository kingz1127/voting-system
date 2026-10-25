# Voting Integrity Limitations

**Last updated:** Batch 11.2

This document states, plainly, what the system **does** guarantee and what it **does not**. It is the single source of truth for what claims about the tally can and cannot be made.

If any other document in this repository appears to contradict this one, this document wins.

## What "integrity" means here

There are multiple distinct properties that are sometimes conflated under "vote integrity":

1. **Vote secrecy** — no one, including admins, can learn how an individual voted.
2. **Vote unlinkability** — no one can link a vote record to a voter identity.
3. **Vote accuracy** — the tallied count reflects the votes that were actually cast.
4. **Tamper-evidence** — unauthorized modification of the tally is detectable.
5. **End-to-end verifiability (E2E-V)** — any observer can independently verify the published result matches the collected votes, without trusting the operator.
6. **Coercion resistance** — a voter cannot prove how they voted to a coercer.
7. **Receipt-freeness** — a voter does not receive proof of how they voted.
8. **Individual verifiability** — a voter can confirm their own vote was counted.

This system achieves (1), (2), and (4) under stated assumptions. It partially achieves (3). It does **not** achieve (5), (6), (7), or (8).

## What the system DOES guarantee

### 1. Vote secrecy against database-only access

A database reader with `SELECT` on `ballot.votes` sees:
- `election_cycle_id`
- `office_id`
- `encrypted_choice` (AES-256-GCM ciphertext)
- `cast_at`

They do **not** see the plaintext choice or the voter identity.

**Assumption:** the AES key is not in the same place as the database. If the attacker also has the key, secrecy fails.

### 2. Vote unlinkability at the schema level

The `votes` table has no column that identifies a voter, device, session, IP, or candidate. The `voter_ballot_status` table (which tracks who voted) has no column that identifies a vote. No foreign key connects the two.

This is enforced by **automated tests**:
- `VoterUnlinkabilityTest` in `ballot-service` fails the build if any forbidden column is added to `votes` or `voter_ballot_status`.
- `VoteCastEventTest` in `votingapp-common` fails the build if any voter identity field is added to the Kafka payload.

These are **structural guarantees**, not just policies.

**Assumption:** a schema change that weakens this would require both adding a column AND modifying the test. A single bug won't break it silently.

### 3. Vote accuracy — one vote per office

Enforced by a **database-level unique constraint** on `voter_ballot_status(voter_id, election_cycle_id, office_id)`. The database, not the application, is the enforcement point.

Verified by `VoteCastingConcurrencyTest`: 100 concurrent inserts for the same voter and office, exactly 1 succeeds, 99 fail with a constraint violation.

**Assumption:** the ballot_token in the Kafka event is unique. If two legitimate votes are cast and one is lost in Kafka, the tally undercounts — but it never double-counts (verified by `TallyIdempotencyUnderConcurrencyTest`).

### 4. Tamper-evidence — hash chain

Every tally entry's `current_hash` includes the previous entry's `current_hash`. Modifying any earlier entry breaks the hash chain. The `GET /tally/{officeId}/export` endpoint exposes the full chain so an external verifier can validate it.

**What this guarantees:**
- Any single-row modification to a tally entry is detectable.
- Any insertion into the middle of the chain is detectable (sequence numbers are unique per `(election, office)`).

**What this does NOT guarantee:**
- A privileged operator who rewrites the **entire chain** from the genesis entry forward would produce a valid chain. Detection requires an external checkpoint (see below).

Verified by `HashChainServiceImplTest` and `HashChainEndToEndTest`.

### 5. Audit trail — append-only at the application layer

The `audit-service`'s repository exposes **only insert methods**. There is no `update` or `delete` path through the application. Every admin action, candidate approval, election closure, voter decision, and recovery request is written to the audit log.

**Assumption:** the database user running `audit-service` does not have `UPDATE` or `DELETE` privileges. In development, the `postgres` superuser is used — this assumption is currently **not** enforced. See "What the system does NOT guarantee" below.

## What the system does NOT guarantee

### A. Not end-to-end verifiable

End-to-end verifiability means: an independent observer can verify that the published tally equals the sum of all validly cast votes, using cryptographic proofs. The observer does **not** trust the operator.

This system does not achieve E2E-V. A voter cannot verify that their vote was counted. A third party cannot verify that the tally excludes fabricated votes. The tally is trusted because it is computed by code that the operator controls.

Achieving E2E-V requires:
- Homomorphic tallying (additive homomorphic encryption, e.g., Paillier) OR
- Mixnets with zero-knowledge proofs (the tally is computed by shuffling + re-encrypting)
- Ballot tracking numbers with public bulletin boards
- Independent verifier software (open-source, separate from the voting app)

None of these is implemented. This is a **fundamental** limitation, not a scope decision — E2E-V voting systems are substantially different from what this project is.

### B. No coercion resistance

A voter can prove how they voted. Specifically:
- A coercer who has the voter's phone can inspect the ballot before submission.
- A coercer who watches the voter's screen sees the vote confirmation.
- The voter receives a `ballotToken` — if this token is correlated with a candidate by the coercer (e.g., by telling the coercer "if I vote for X, the token will be shown at time T"), the choice can be inferred.

Real systems achieve coercion resistance through **receipt-freeness** — a voter cannot prove how they voted even if they want to. This usually requires re-voting (the last vote wins, so a coercer can't trust an earlier ballot), or decrypting ballots after they leave the polling station.

This system has neither. The vote is encrypted immediately; re-voting is not supported; the ballotToken is deterministic for that vote.

### C. No individual verifiability

A voter cannot confirm their vote was included in the tally. They can confirm:
- The vote was accepted (`POST /votes` returned 200 with a `ballotToken`).

They cannot confirm:
- The vote was published to Kafka.
- Tally-service counted it.
- The count appears in the aggregate.

Achieving individual verifiability requires:
- The `ballotToken` appears in the published `tally.updated` event (it doesn't — the event contains aggregates only).
- A public bulletin board lists every accepted ballotToken.
- A published aggregation that references the tokens counted.

None is implemented.

### D. Hash chain is tamper-evident, not tamper-proof

A hash chain detects unauthorized modifications only if:
- The verifier has a **reference point** for the expected chain head, obtained from a source the attacker cannot modify.
- The attacker does not have write access to the entire chain and the reference point.

In this system:
- The reference point is **not** maintained externally. There's no public log, no signed checkpoint, no timestamped publication.
- A `DBA` with `UPDATE` privileges on `tally_entry` can rewrite the entire chain from the genesis entry forward. The resulting chain is self-consistent — the verifier would accept it.
- Detection requires the operator to voluntarily publish a signed chain head at intervals. This is not implemented.

**Practical implication:** if you do not trust the operator, you cannot use the hash chain to detect a full-chain rewrite. You can only detect **partial** modifications (single rows, insertions) made by someone who doesn't control the whole chain.

### E. Shared AES key — single point of trust

Ballot-service and tally-service share the same `BALLOT_AES_KEY == TALLY_AES_KEY`. This means:

- **Compromise of either service reveals all votes.** An attacker who compromises ballot-service at any point can decrypt all votes it encrypts (or has encrypted, if the key persists). Same for tally-service.
- **Compromise of the key at rest (`.env`, K8s Secret) reveals all votes.** Anyone with access to the key can decrypt the entire `votes` table.

The correct production answer is **asymmetric encryption** (RSA-OAEP for the data key) so that ballot-service encrypts with a public key and only tally-service has the private key. Or a **KMS** that holds the key and decrypts only on request.

Neither is implemented. Documented as decision D6.

### F. Operator can tamper with vote intake

The system trusts ballot-service to cast the votes it receives. If ballot-service is compromised (or an operator deploys modified code), votes can be added, dropped, or reordered before they reach Kafka.

There is no external witness of the vote intake. No public bulletin board logs "vote cast at time T with token X". The only record of a vote is inside `ballot.votes`, controlled by ballot-service.

**This is a design decision, not a bug.** A real E2E-V system would publish a bulletin board that any observer can audit. This project doesn't.

### G. No independent verification of results

The tally is computed by a single service (tally-service) controlled by the operator. There is no second implementation, no cross-check, no independent computation.

If you want to verify the tally yourself, you'd need to:
1. Get the raw `votes.encrypted_choice` rows (needs DB access).
2. Get the AES key (needs `.env` access).
3. Write your own decryption and aggregation.
4. Compare against the published `tally_entry` rows.

Step 2 is where the trust breaks — you have to trust the operator's key to verify the operator's tally. This is circular.

### H. Coercion via audit trail

Some audit events (e.g., "vote accepted") could, in principle, be used to correlate a voter's activity with a vote. In this system, audit events do **not** include vote data — the `audit.log` topic forbids `vote.cast` subscription. But if a future change adds a "vote accepted" audit event with the voter's ID, that would deanonymize votes via audit.

This is enforced by `TopicSubscriptionTest` in audit-service, which fails the build if any listener subscribes to `vote.cast` or `tally.updated`. **This test is the guarantee.**

### I. No dead-letter handling

A `vote.cast` event that fails decryption will be retried by tally-service's Kafka consumer **indefinitely**. There is no dead-letter queue, no max-retry limit, no operator alert.

If a vote is lost or corrupted before reaching tally (e.g., a malformed payload from a buggy ballot-service), the tally silently undercounts for that vote. The undercount is not observed by anything.

Real systems have a DLQ and reconciliation.

### J. Audit log is app-level append-only, not DB-level

The audit-service's code has no `update` or `delete` path. But the database user (`postgres`) has full access. A DBA can:
- `UPDATE audit_log_entry SET reason = 'fake' WHERE id = '...'`
- `DELETE FROM audit_log_entry WHERE action_type = 'ADMIN_ASSIGNED'`

The application won't notice. The chain (if you consider audit as chained) doesn't apply — audit entries are not hash-chained.

Production would:
- Grant the audit-service DB user only `INSERT` and `SELECT`.
- Grant no `UPDATE`/`DELETE` to any user except a break-glass procedure.
- Mirror the audit log to an append-only external store (e.g., S3 Object Lock, immutable log).

None of this is implemented. Documented as decision D5's caveat.

### K. Timing correlation in small elections

The `votes` table records `cast_at` timestamps. In a large election, thousands of votes per second make correlation impossible. In a **small** election (e.g., a student union with 20 voters), the timing of a vote could correlate with the voter's known activity.

Mitigations that are not implemented:
- Round timestamps to the nearest minute.
- Batch votes for 60 seconds, then insert in random order.
- Decouple `cast_at` from the actual submission time by random delay.

For a demo with 2–3 voters, this is a non-issue. For a real small election, it would be.

## What this system IS suitable for

Given the above, the system is suitable for:

- **Educational demonstrations** — showing how microservices coordinate for a voting flow.
- **Portfolio projects** — demonstrating that the builder understands vote secrecy, unlinkability, and hash chains.
- **Internal polls** in a setting with:
    - A trusted operator (you run it, you trust yourself).
    - A small voter base (timing correlation doesn't matter).
    - No legal requirement for verifiability or coercion resistance.
    - No adversarial insider threat.

## What this system is NOT suitable for

- **Legally binding public elections.** Even ignoring the legal issues (INEC monopoly), the cryptographic guarantees are insufficient.
- **High-stakes internal elections** (e.g., a corporate board vote) where an adversary could compromise a service.
- **Any election where a coercer has access to voter devices.**
- **Any election where a voter demands proof that their vote was counted.**

## If you need stronger guarantees

Study these systems as reference designs:

- **Helios** (Adida et al.) — web-based E2E-V with ballot tracking.
- **Belenios** (Cortier et al.) — receipt-free, verifiable voting.
- **STAR-Vote** (Bell et al.) — end-to-end with paper audit.
- **Estonian i-Voting** — production system, dual envelope encryption with mixnets.

All of these are years of engineering beyond what this project attempts. They are not "improvements to make" — they are a fundamentally different class of system.

## Summary table

| Property | Guaranteed? | Notes |
|---|---|---|
| Vote secrecy (DB only) | ✅ | Unless AES key also compromised |
| Vote unlinkability (schema) | ✅ | Enforced by tests |
| One vote per office | ✅ | Enforced by DB constraint |
| Tamper-evidence (partial) | ✅ | Hash chain; single-row modifications detected |
| Tamper-evidence (full) | ❌ | Full-chain rewrite by DBA undetectable |
| End-to-end verifiability | ❌ | Not attempted |
| Coercion resistance | ❌ | Not attempted |
| Receipt-freeness | ❌ | Not attempted |
| Individual verifiability | ❌ | Not attempted |
| Dead-letter handling | ❌ | Failed votes retry indefinitely |
| Independent verification | ❌ | Requires trusting operator's key |
| Audit immutability (DB level) | ❌ | App-level only; production should harden |
| Timing correlation resistance | ❌ | Not implemented |

**This system is a demonstration of microservices architecture for voting, not a cryptographic voting system.**
# Incident Response

**Last updated:** Batch 11.3

What to do when something goes wrong: suspected breach, data exposure, key compromise, election anomaly, or service outage. This document is scoped to the system as built. It is not a claim of production readiness.

**This is a personal project.** There is no on-call rotation, no SOC, and no formal escalation chain. The procedures below are for a solo developer running the system locally or for a small, non-official election. Adapt them for larger deployments.

## Severity levels

| Severity | Definition | Response time | Who is notified |
|---|---|---|---|
| **SEV-1** | Active vote manipulation, AES/JWT key compromise, or evidence of unauthorized admin actions during a live election | Immediate | Operator and anyone with an interest in the election |
| **SEV-2** | Confirmed data breach involving voter PII or session tokens, service outage during a live election, or hash-chain break | Within 1 hour | Operator |
| **SEV-3** | Single service down on a non-critical path, sustained rate-limit trigger, or suspicious but unconfirmed activity | Within 24 hours | Operator |
| **SEV-4** | Performance degradation, individual user complaint, or minor bug | Next business day | Operator |

## Incident categories

### 1. Suspected unauthorized access

**Symptoms:**

- Audit log shows admin actions you did not authorize.
- New admin assignments you did not create.
- Login from an unfamiliar device (check the `device_session` table).
- Failed authentication attempts spiking in gateway logs.

**Immediate actions (SEV-1 or SEV-2):**

#### Step 1: Freeze the affected account

```cmd
docker exec votingapp-postgres psql -U postgres -d auth ^
  -c "UPDATE user_account SET status = 'LOCKED' WHERE id = '<uuid>';"
```

This does not revoke active sessions. Revoke them separately.

#### Step 2: Revoke all sessions for the account

Use the session key pattern supported by your actual Redis implementation. For example, if the application stores individual keys using this pattern:

```cmd
docker exec votingapp-redis redis-cli --scan --pattern "session:<user-id>:*"
```

Inspect the returned keys before deleting them. Redis `DEL` does not automatically expand wildcards.

If the scope is unclear, flushing the entire Redis database is a broader option:

```cmd
docker exec votingapp-redis redis-cli FLUSHDB
```

**Warning:** `FLUSHDB` deletes all keys in the selected Redis database, not just sessions. Confirm the database and understand the effect on rate limits, caches, and other stored state before using it. Every affected active user may need to log in again.

Rotate the JWT signing key if you suspect token forgery. See **Credential compromise (JWT signing key)** below.

#### Step 3: Snapshot the state before making further changes

```cmd
docker exec votingapp-postgres pg_dumpall -U postgres > incident-<timestamp>.sql
docker cp votingapp-audit:/var/log ./incident-logs-<timestamp>
```

Store evidence in a restricted location. The database dump may contain sensitive personal information and credentials or other sensitive configuration data may be present in logs. Protect the files and record their provenance.

The commands above are examples: confirm the actual container names, paths, database access, and available storage before running them.

#### Step 4: Query the audit log for the affected account

```cmd
curl "http://localhost:8080/audit?actorId=<uuid>" -H "Authorization: Bearer <superadmin-token>"
```

Record every relevant action taken during the last 24 hours.

#### What NOT to do

- Do not delete the account; preserve the audit trail.
- Do not restart services until you have captured available logs and evidence, unless containment requires immediate action.
- Do not modify the audit log.
- Do not assume an account lock invalidates existing access tokens.

### 2. Credential compromise (JWT signing key)

If `JWT_SIGNING_KEY` has leaked:

#### Step 1: Generate a new key

Use a cryptographically secure random-number generator rather than relying on PowerShell's `Get-Random` for security-sensitive key generation.

For example, in PowerShell with .NET:

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
$rng.Dispose()
```

This generates 32 random bytes encoded as Base64. Confirm that the application expects the same key format and length.

#### Step 2: Update `.env`

```dotenv
JWT_SIGNING_KEY=<new-value>
```

Do not commit the secret or paste it into incident reports.

#### Step 3: Restart affected services

```cmd
docker compose up -d auth-service api-gateway
```

Confirm that the services load the new key and that token validation behaves as expected. If other services validate JWTs independently, they may also need configuration updates or restarts.

#### Step 4: Revoke sessions

```cmd
docker exec votingapp-redis redis-cli FLUSHDB
```

This is a broad action. Confirm the Redis database and its contents first. Prefer targeted invalidation if the application's session implementation supports it.

Notify all admins that they must log in again.

**Important:** Rotating a JWT signing key invalidates tokens signed with the old key only if all relevant verifiers have switched to the new key and do not continue trusting the old key. Verify this behavior in the deployed configuration.

#### Step 5: Audit activity

```cmd
curl "http://localhost:8080/audit?actionType=ADMIN_ASSIGNED" -H "Authorization: Bearer <new-superadmin-token>"
```

Any admin assignment you did not authorize is a red flag. Preserve evidence and investigate before reversing changes, so you do not destroy information needed for the investigation.

**Consequence:** Active sessions may be terminated, and tokens signed with the compromised key must no longer be trusted.

### 3. Credential compromise (AES key / vote decryption)

If `BALLOT_AES_KEY` or `TALLY_AES_KEY` has leaked:

This is a severe incident. Depending on the encryption design, a leaked key may expose historical encrypted votes and any future data encrypted with that key.

#### Step 1: Contain the compromise

If the tally service can decrypt votes using the compromised key, consider stopping it while preserving evidence:

```cmd
docker compose stop tally-service
```

Do not assume stopping the tally service alone prevents all access to encrypted votes. Identify every service, user, and process that has access to the key or encrypted data.

#### Step 2: Do not rotate the key casually

Rotating a key without re-encrypting existing data can make historical votes unreadable. The correct response depends on the encryption architecture, key separation, and the scope of the compromise.

**Option A — Destructive rotation**

Rotate the key and accept that votes encrypted only under the old key will no longer be decryptable. This may be acceptable only in a disposable test environment or before any votes have been cast.

Do not use this approach for an election whose results or records must be preserved.

**Option B — Re-encryption**

Develop and test a migration process that:

1. Reads every relevant encrypted vote record.
2. Decrypts each record using the old key in a controlled environment.
3. Re-encrypts it using the new key and the required encryption parameters.
4. Verifies the migrated records before committing the change.
5. Preserves the original data and takes a verified backup first.
6. Uses appropriate transaction boundaries, rollback planning, and access controls.

A single database transaction may not be practical for a large migration. Test the approach against a disposable copy first. Never destroy the old key until recovery and verification requirements have been satisfied.

**Option C — Preserve evidence and rotate for future elections**

If the election is over and a safe migration is not feasible, preserve the evidence, document the breach, restrict access, and rotate keys for future elections. Do not represent historical vote confidentiality as intact if it has been compromised.

For a personal project, Option A may be acceptable for disposable test data; Option C may be appropriate when preserving the historical evidence matters. Option B requires careful implementation and validation.

#### Step 3: Investigate how the key leaked

Check:

- `.env` file permissions.
- Whether `.env` was committed to Git:

  ```cmd
  git log --all --full-history -- .env
  ```

- Whether the key was logged:

  ```cmd
  grep -r "BALLOT_AES_KEY" logs/
  ```

  This command assumes a Unix-like shell. Use an equivalent search command on Windows if needed.

- Whether the key was embedded in a Docker image or image layer. Inspect image history, while remembering that history alone may not reveal every exposure.
- Whether the key was exposed through container environment configuration:

  ```cmd
  docker inspect <container>
  ```

  Inspect output privately. Environment variables are often visible through container inspection in development environments; do not publish the output.

#### Step 4: Rotate and document

Update `.env` and restart the affected services only after verifying the new key configuration and the recovery plan. Depending on the architecture, `ballot-service`, `tally-service`, or additional services may require updates.

Record the incident in `docs/incidents/` and in the appropriate audit trail without including the secret itself.

**Consequence:** Depending on the recovery option, prior votes may be lost or recovered under the new key. Either way, election confidentiality or integrity may have been compromised. Document the impact honestly.

### 4. Evidence of vote manipulation

**Symptoms:**

- Tally counts increase without a corresponding `vote.cast` event.
- `processed_ballots` has fewer entries than the tally aggregates suggest.
- Hash-chain verification fails on export.
- A `voter_ballot_status` row shows `has_voted = true` for a voter who never voted.

**Immediate actions (SEV-1):**

#### Step 1: Pause vote intake

There is no dedicated endpoint for this in the documented system. The safest available option may be to stop `ballot-service`:

```cmd
docker compose stop ballot-service
```

This prevents new votes from being accepted by that service while it is stopped. Existing records and queued events remain subject to their own integrity and retention guarantees.

#### Step 2: Export the tally chain

Export the chain for every affected office:

```cmd
curl "http://localhost:8088/tally/<office-id>/export?electionCycleId=<election-id>" -o tally-export-<timestamp>.json
```

The export is expected to include `previousHash` and `currentHash` for each entry. Verify that these fields and the hashing implementation match the actual service.

A verifier can check the following logic:

```text
For each entry N:

SHA256(
  election_cycle_id || "|" ||
  office_id || "|" ||
  candidate_id || "|" ||
  aggregate_count || "|" ||
  previous_hash_N
) == current_hash_N

For each entry N:

current_hash_N == previous_hash_(N+1)
```

The formula above is illustrative. Use the exact field order, serialization, character encoding, and hash implementation used by the application. A verifier that uses a different canonical representation can report false failures.

Any unexplained mismatch requires investigation.

#### Step 3: Compare Kafka offsets and processed ballots

For example:

```cmd
docker exec votingapp-kafka /opt/kafka/bin/kafka-run-class.sh kafka.tools.GetOffsetShell ^
  --bootstrap-server localhost:9092 --topic vote.cast
```

Confirm the Kafka version and the availability of this command in the container. The command may differ across Kafka distributions and versions.

Do not assume that the topic's total offset or message count equals the number of unique votes processed. Kafka offsets can include gaps, and events may be retried, duplicated, or processed by multiple consumers. Compare the relevant partition offsets, consumer progress, event identifiers, and database records.

Compare the evidence against:

```sql
SELECT COUNT(*) FROM processed_ballots;
```

The exact query and table schema should be verified against the deployed database. Investigate discrepancies rather than treating a simple count comparison as proof of manipulation.

#### Step 4: Preserve evidence

Snapshot the relevant databases, Kafka state where feasible, service logs, configuration versions, and audit records before making changes.

#### Step 5: Decide and communicate

If manipulation is confirmed, treat the election result as invalid until an independent investigation establishes what can be trusted. Document the finding and communicate it to the relevant stakeholders.

### 5. Service outage during a live election

**Symptoms:** One or more critical services—`ballot-service`, `tally-service`, `live-results`, or the API gateway—is unreachable.

**Immediate actions (SEV-1 if within the voting window):**

#### Step 1: Identify the scope

```cmd
docker compose ps
```

Identify services that are unhealthy, exited, or repeatedly restarting.

#### Step 2: Get logs

```cmd
docker compose logs <service> --tail 200
```

#### Step 3: Check common causes

| Cause | Checks and possible response |
|---|---|
| Spring Boot crash | Inspect logs for `Exception` or `Application run failed`. After capturing evidence and checking the cause, restart the affected service if appropriate. |
| Database connection refused | Check whether PostgreSQL is healthy using `docker compose ps`. Verify credentials, network connectivity, and database readiness before restarting anything. |
| Kafka unreachable | Check Kafka health, broker connectivity, topic availability, and consumer progress. Restart only after preserving relevant logs and state. |
| Out of memory | Use `docker stats`. Check container limits and Docker Desktop memory allocation before changing resource settings. |

A restart command, when appropriate, is:

```cmd
docker compose restart <service>
```

#### If the gateway is down

If downstream services are healthy, clients may be able to access a downstream service directly in a development environment. Do not bypass the gateway for a real election unless the alternative path has been explicitly designed, secured, and tested.

A failed request may not mean the vote was lost; it may mean the client did not receive a response. Verify the vote's persisted status before asking the user to retry, because an unverified retry could produce duplicate submissions or confusion.

For a demo, wait for the gateway to recover and verify the affected transactions. For a real election, document the outage duration and assess the impact before resuming.

#### If `ballot-service` is down

Votes cannot be accepted through that service.

After capturing logs and diagnosing the cause, recovery may involve:

```cmd
docker compose restart ballot-service
```

Verify the service is healthy and test the complete vote-submission path before resuming voting.

#### If `tally-service` is down

Votes may still be accepted and queued in Kafka, depending on the architecture. Once the tally service returns, it may process the backlog.

Votes are not guaranteed to be recoverable merely because Kafka is running. Confirm topic retention, replication, consumer offsets, processing idempotency, and database consistency.

#### If `live-results` is down

Aggregate updates may no longer be broadcast. Users may still be able to query a tally snapshot through:

```http
GET /tally/{officeId}
```

Confirm that the endpoint is available and returns appropriate results. Restart `live-results` after capturing evidence and diagnosing the outage.

#### Step 4: Communicate

If the outage affects voters, provide a clear notice explaining the interruption and what users should do. Do not claim that all submitted data was preserved until it has been verified.

If the issue is internal and does not affect users, record it and recover according to the incident's severity.

### 6. Data breach (voter PII exposure)

**Symptoms:** Unauthorized access to identity, voter, or notification databases. Exposed data may include voter names, email addresses, jurisdiction, or selfie references.

**Immediate actions (SEV-2):**

#### Step 1: Contain the breach

If the breach is through a service, consider stopping or isolating the affected service after preserving relevant evidence.

If unauthorized access is through database credentials, restrict the compromised access and rotate the relevant credentials.

For example, changing the PostgreSQL `postgres` account password may look like this:

```sql
ALTER USER postgres PASSWORD '<new-password>';
```

Do not run this example blindly. Confirm which database account was compromised and which services depend on it. Prefer dedicated least-privilege service accounts over using the PostgreSQL superuser throughout the application.

Update the appropriate secret configuration and restart or reconfigure the services that use the changed credentials. Confirm that old credentials no longer work.

#### Step 2: Determine the scope

Review available audit logs, database logs, service logs, access history, and network evidence for unusual activity.

PostgreSQL does not necessarily log every query by default. For future development investigations, query logging can be configured where appropriate, but logging all statements may expose sensitive values and generate large amounts of data. Use careful access controls, retention limits, and redaction.

#### Step 3: Assess notification obligations

Determine what information was exposed, how many people may be affected, the likely risks, and the applicable legal obligations.

Under Nigeria's data-protection framework, notification obligations depend on the circumstances and applicable requirements. The relevant regulatory notification deadline is not a substitute for checking the exact legal criteria and current guidance. Consult the Nigeria Data Protection Commission and qualified privacy counsel promptly when an actual breach may affect real data subjects.

For a personal project with no real voters, the real-world notification scenario may be hypothetical. Still, document how it would be assessed.

#### Step 4: Document the incident

Use the incident report template below. Record the evidence, containment steps, scope assessment, and notification decisions without exposing sensitive personal information unnecessarily.

### 7. Hash-chain verification failure

**Symptoms:** The export verifier reports a chain break because `current_hash` at entry N does not match the recomputed hash, or because `current_hash_N != previous_hash_(N+1)`.

**Immediate actions (SEV-2):**

#### Step 1: Preserve the data

Do not modify the database to make the chain appear valid. Any modification may make forensic analysis harder.

#### Step 2: Export the full chain

```cmd
curl "http://localhost:8088/tally/<office-id>/export?electionCycleId=<election-id>" -o chain-<timestamp>.json
```

#### Step 3: Locate the break

The verifier should identify the first invalid entry. If it does not, inspect the chain manually:

1. Find the first entry whose `current_hash` does not match the hash recomputed from the entry's canonical content.
2. Find the first entry whose `previous_hash` does not match the preceding entry's `current_hash`.

#### Step 4: Determine the cause

- **Unauthorized modification:** Someone edited the database directly. Treat this as potential tampering and investigate.
- **Hashing bug:** Recompute a known entry using the application's exact implementation. If the expected and computed hashes differ, investigate the code, serialization, and input data.
- **Data corruption:** Check PostgreSQL logs and storage history for errors, incomplete restores, or disk failures.

The project has eight hash-function unit tests, but passing unit tests does not prove that every stored chain is valid.

#### Step 5: Recover only after preserving evidence

If tampering is confirmed, snapshot the affected state and determine what can be trusted before considering recovery from a known-good backup or replaying `vote.cast` events from Kafka.

Replaying events must be performed with a tested recovery procedure that accounts for event IDs, idempotency, consumer offsets, duplicate delivery, and existing database state. Blind replay may duplicate counts or create inconsistencies.

If corruption is confirmed, restore from a verified backup and validate the recovered chain and totals.

If the cause remains unknown, stop the tally service if needed to prevent further changes and investigate without altering the original evidence.

### 8. Election configuration error (wrong office or jurisdiction)

**Symptoms:**

- A candidate appears on ballots they should not appear on.
- Voters cannot see a race for which they should be eligible.

**Immediate actions:**

#### Step 1: Identify the affected office

```cmd
docker exec votingapp-postgres psql -U postgres -d election -c "SELECT * FROM office WHERE id = '<office-id>';"
```

Compare `jurisdiction_level` and `jurisdiction_value` against the authoritative source data for the test election.

#### Step 2: Correct the configuration safely

There is no endpoint to edit an office after creation. This is deliberate: editing election configuration after voting starts can create an opportunity for fraud.

Possible options:

- **Force-close the affected election cycle:** Use `POST /elections/{id}/force-close` as a Super Admin with a documented reason. Verify that the endpoint actually prevents further voting for the affected cycle.
- **Delete the office directly in SQL:** This is dangerous and may break foreign-key relationships or leave inconsistent records across services. It is not recommended as a routine incident response.
- **Create a corrected election cycle:** Force-close the old cycle, validate the replacement configuration, and notify affected users before resuming voting.

#### Step 3: Investigate ballot eligibility

If the office configuration is correct but voters still see the wrong race, investigate the ballot-service eligibility logic.

Review `EligibilityCheckServiceTest`. The project documentation states that all six office types are covered by tests, but this does not guarantee that all real-world jurisdiction edge cases are covered.

If a genuine gap is found, add a regression test, fix the bug, rebuild the service, and verify the complete eligibility flow before resuming voting.

**Consequence:** Votes cast for an incorrectly configured race may be invalid for that office. Preserve the affected records and evidence. Force-close and restart with correct configuration only after the impact and recovery plan have been assessed.

### 9. Duplicate vote detected

**Symptoms:**

- `voter_ballot_status` contains two rows for the same voter, election, and office, despite the expected unique constraint.
- The tally count for an office exceeds the number of unique voters who voted.

This should be prevented by the database constraint. If it happens, investigate immediately.

#### Step 1: Check the constraint

```cmd
docker exec votingapp-postgres psql -U postgres -d voter -c "\d voter_ballot_status"
```

Look for the expected `uq_voter_office` unique constraint.

#### Step 2: Restore the constraint if it is missing

First, inspect and preserve the data. Do not delete duplicate rows until you have determined which records are valid and how they relate to the ballot and tally event histories.

The following is an example of how the constraint may be added **only after the schema and existing data have been checked**:

```sql
ALTER TABLE voter_ballot_status
ADD CONSTRAINT uq_voter_office
UNIQUE (voter_id, election_cycle_id, office_id);
```

If duplicates already exist, this statement will fail until they are resolved.

The following query can identify duplicate groups:

```sql
SELECT
    voter_id,
    election_cycle_id,
    office_id,
    COUNT(*) AS duplicate_count
FROM voter_ballot_status
GROUP BY voter_id, election_cycle_id, office_id
HAVING COUNT(*) > 1;
```

**Do not automatically delete rows using an arbitrary ID comparison.** Duplicate records may have different histories or links to ballots. Preserve the original records, determine the cause, and reconcile them against the audit log and vote events before making a documented correction.

If the constraint exists but duplicates appear anyway, investigate schema drift, database corruption, the actual table being queried, and whether the deployed schema matches the expected one.

#### Step 3: Cross-check the tally

Count unique voters marked as having voted:

```sql
SELECT COUNT(*)
FROM (
    SELECT voter_id
    FROM voter_ballot_status
    WHERE election_cycle_id = '<election-id>'
      AND office_id = '<office-id>'
      AND has_voted = true
    GROUP BY voter_id
) AS sub;
```

Compare this with the latest tally aggregate:

```sql
SELECT aggregate_count
FROM tally_entry
WHERE election_cycle_id = '<election-id>'
  AND office_id = '<office-id>'
ORDER BY sequence_number DESC
LIMIT 1;
```

These values should be reconciled against the application's actual voting rules and data model. A discrepancy can indicate a serious bug, delayed processing, duplicate events, inconsistent records, or an attack; it does not by itself prove which explanation is correct.

Preserve the evidence and investigate before changing records or resuming voting.

## Incident log template

For every SEV-1 or SEV-2 incident, record the following.

Save each report as `docs/incidents/YYYY-MM-DD-<slug>.md`.

```markdown
# Incident Report — <short description>

**Date:** YYYY-MM-DD
**Severity:** SEV-X
**Duration:** from HH:MM to HH:MM (approx X hours)
**Affected components:** <services, databases>
**Impact:** <what users experienced>
**Detection:** <how it was discovered — alert, user report, manual inspection>

## Timeline
- HH:MM — event
- HH:MM — action taken
- HH:MM — recovered

## Root cause
<Description. Be honest. "Unknown" is an acceptable answer if you don't know.>

## Evidence
- Log files: <path or link>
- DB snapshots: <path>
- Audit log entries: <filter used>

## What worked
<Mitigations that resolved the issue or contained it.>

## What didn't work
<Steps that failed or made things worse.>

## Corrective actions
- [ ] Action 1 (owner: self, due: date)
- [ ] Action 2
- [ ] ...

## Data breach notification required?
- [ ] NDPA (Nigeria) — Y/N
- [ ] Affected users — Y/N (list)
- [ ] Public disclosure — Y/N
```

Incident reports form part of the permanent record. Store them with appropriate access controls and avoid including passwords, signing keys, encryption keys, access tokens, or unnecessary voter PII.

## Communication templates

### For voters (if the outage affects them)

**Service interruption notice**

**Date:** `<date>`

**Duration:** `<start>` to `<end>`

**Impact:** During this window, some users may have been unable to log in or cast votes.

**Status:** `<investigating / resolved>`

If you experienced an issue during this window, please log in and verify your voting status when the service is available. If you believe your vote was not cast, contact support.

Only state that submitted data was preserved after that has been verified. If the investigation is ongoing, say so rather than promising that all votes were retained.

### For admins (if a security incident affects them)

**Security incident notification**

**Date:** `<date>`

**Affected accounts:** `<scope>`

**Action taken:** We rotated the JWT signing key at `<time>` and invalidated affected sessions, where applicable.

**What you need to do:** Log in again with your credentials. If you notice unusual activity, report it immediately.

If you were in the middle of an action when the rotation occurred, verify whether the action completed as expected before attempting it again.

## What to do after every incident

1. **Write the incident report within 24 hours.** Do it while the details are fresh.
2. **Fix the root cause**, not just the symptom.
3. **Add a regression test** that would have caught the incident. For example, if a service crashed on malformed input, add a test for that input. If the issue was unauthorized database write access, improve the process for granting and revoking permissions.
4. **Update the relevant documentation**, including this file, `docs/security-threat-model.md`, and `docs/troubleshooting.md`.
5. **Re-run the restore drill** if the incident involved data loss or corruption. Verify that the backup is usable before relying on it again.
6. **Review secrets and access permissions.** Rotate any credentials that may have been exposed.
7. **Verify recovery before resuming operations.** Confirm service health, data consistency, auditability, and the correctness of affected election records.

## What is NOT covered here

- **Formal forensics:** There is no tooling for memory dumps, network capture, or chain of custody. For a real investigation, engage a qualified digital-forensics professional.
- **Regulatory filings:** Data-protection laws may require specific forms, recipients, and timelines. This document does not provide prepared filings.
- **Insurance:** No cyber-liability insurance is included for this personal project.
- **Legal advice:** This document is not legal advice.

For a personal project, these procedures provide a starting point for responding to the incident categories described above. For any deployment involving real voters, sensitive real-world data, or consequential election results, engage qualified security, privacy, legal, and election professionals before operating the system.

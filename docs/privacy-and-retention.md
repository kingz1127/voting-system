# Privacy and Data Retention

**Last updated:** Batch 11.2

**This is not legal advice.** It is an engineering document that
inventories what personal data the system collects, why, how long it is
kept, and how it can be deleted. It is written to support a future
review against the Nigeria Data Protection Act 2023 (NDPA) and any other
applicable law. It does not claim compliance.

## Data inventory

Every category of personal data the system stores, with its purpose,
legal basis (as a checklist item, not a determination), and retention.

### 1. Identity data (`identity.identity_registration`)

  ------------------------------------------------------------------------------------
Field                   Purpose           Sensitivity              Retention
  ----------------------- ----------------- ------------------------ -----------------
`full_name`             Legal identity    Personal data            Until identity is
for eligibility                            revoked or
verification                               account is
deleted

`year_of_birth`         Age gate (≥18)    Personal data            Same as identity
(age-adjacent)

`lga_of_origin`         Jurisdiction      Personal data            Same as identity
context

`state_of_origin`       Jurisdiction      Personal data            Same as identity
context

`state_of_residence`    Jurisdiction for  Personal data            Same as identity
voter                                      
registration

`email`                 Delivery of App   Personal data            Same as identity
Identity Number,                           
OTPs, recovery

`selfie_ref`            Manual facial     **Biometric-adjacent**   Should be deleted
review (stored as                          after manual
a file reference)                          review; see
deletion section

`app_identity_number`   The issued        Identifier               Same as identity
identity
  ------------------------------------------------------------------------------------

**Minimum collection principle:** The system collects only what the
eligibility gate and the App Identity Number issuance require. It does
not collect phone numbers, addresses, government IDs (NIN), or any data
beyond the above.

**Selfie handling is the weakest point.** The `selfie_ref` field points
to a file. The system does **not** currently: - Encrypt the file at rest
beyond what the OS provides. - Delete the file after manual review. -
Provide a way for the user to request deletion.

This is documented as a limitation.

### 2. Authentication data (`auth.*`)

  -------------------------------------------------------------------------------------------
Field                                 Purpose           Sensitivity       Retention
  ------------------------------------- ----------------- ----------------- -----------------
`user_account.password_hash`          Login             High ---          Until account is
verification      credential        deleted
(BCrypt)

`user_account.voter_id`               Login identifier  Identifier, not   Until account is
secret            deleted

`user_account.app_identity_number`    Link to identity  Identifier        Until account is
deleted

`user_account.biometric_enrolled`     Track device      Operational       Until account is
biometric state   metadata          deleted

`device_session.device_id`            Single-device     Device            Until session is
enforcement       fingerprint       revoked or
account is
deleted

`device_session.session_token_hash`   Session           High ---          Until session is
validation        equivalent to     revoked
session secret    (immediate) or
expires

`otp_code.code_hash`                  OTP validation    High --- one-time Deleted after use
credential        or expiry (5 min)

`recovery_request.*`                  Account recovery  High              Deleted after
workflow                            recovery
completes or is
cancelled
  -------------------------------------------------------------------------------------------

**What is NOT collected:** IP address, geolocation, browser fingerprint,
device model, OS version. Only the device_id (a client-generated UUID)
is tracked.

**Note:** `device_id` is client-supplied, not cryptographically
attested. An attacker who steals a device can't be distinguished from
the legitimate user by device_id alone. See
`docs/security-threat-model.md`.

### 3. Voter data (`voter.*`)

  ------------------------------------------------------------------------------------------------
Field                                  Purpose               Sensitivity       Retention
  -------------------------------------- --------------------- ----------------- -----------------
`voter_profile.registered_state`       Jurisdiction          Personal data     Until account is
eligibility                             deleted

`voter_profile.registered_lga`         Jurisdiction          Personal data     Until account is
eligibility                             deleted

`voter_profile.registered_ward`        Jurisdiction          Personal data     Until account is
eligibility                             deleted

`voter_profile.senatorial_district`    Jurisdiction          Personal data     Until account is
eligibility                             deleted

`voter_profile.federal_constituency`   Jurisdiction          Personal data     Until account is
eligibility                             deleted

`voter_profile.verification_status`    Track verification    Operational       Until account is
state                                   deleted

`voter_profile.verified_by`            Audit trail           Operational       Until account is
deleted (link to
admin)

`voter_profile.rejection_reason`       Record why a voter    Operational       Until account is
was rejected                            deleted

`voter_ballot_status.has_voted`        One-vote-per-office   **Sensitive** --- Until election is
enforcement           reveals whether a closed and
voter voted       results are
final; **then
should be
retained only as
aggregate**
  ------------------------------------------------------------------------------------------------

**Critical design decision:** `voter_ballot_status` is written via
voter-service but is logically a ballot-tracking table. It does not
store **who the voter voted for**, only **whether they voted for each
office**. This is the design intent (see D5).

**Retention nuance:** `voter_ballot_status.has_voted` must be retained
to prevent double voting during an election. After the election is
closed and results are certified, this table can be deleted without
breaking the audit trail (the vote is already counted in
`tally.tally_entry`). Deleting it after each election reduces the "who
voted" data to a minimum.

### 4. Vote data (`ballot.votes`, `tally.*`)

  ----------------------------------------------------------------------------------------
Field                              Purpose           Sensitivity       Retention
  ---------------------------------- ----------------- ----------------- -----------------
`votes.encrypted_choice`           The vote          **Sensitive** --- Retain for the
(ciphertext)      secrets of the    duration of the
election          election and any
audit period

`votes.cast_at`                    Timing            Sensitive if      Retain with the
correlated        vote

`votes.election_cycle_id`,         Context           Public            Retain with the
`office_id`                                                            vote

`outbox.payload`                   Reliable          Sensitive         Deleted after
publication       (contains         `sent_at` is set
ciphertext)       (polled and
marked sent)

`processed_ballots.ballot_token`   Idempotency       Pseudonymous      Retain as long as
needed to dedupe;
can be deleted
after election
closure

`tally_entry.*`                    The tally         Public aggregates Retain
indefinitely
(audit)

`tally_entry.previous_hash`,       Tamper-evidence   Public            Retain with the
`current_hash`                                                         tally
  ----------------------------------------------------------------------------------------

**No voter identity is ever written to `votes`.** Verified by
`VoterUnlinkabilityTest`.

**Retention discussion:** - `votes` is the cryptographic record of the
election. Deleting it destroys the ability to re-verify the tally.
Retain it. - After the audit period (typically the legal challenge
window for the election type), you may decide to retain only the tally
entries and delete `votes`. But **without the ciphertext and key, you
cannot re-derive the tally** --- this is a documented tradeoff. -
`processed_ballots.ballot_token` can be deleted after election closure;
it's only used for idempotency.

### 5. Notification data (`notification.notification_log`)

  -----------------------------------------------------------------------
Field             Purpose           Sensitivity       Retention
  ----------------- ----------------- ----------------- -----------------
`recipient`       Who the           Personal data     90 days
notification went                   (recommended)
to

`type`,           Operational       Low               90 days
`channel`,        tracking                            
`status`

`error_message`   Debug delivery    Low               90 days
failures

`sent_at`,        Timing            Low               90 days
`created_at`
  -----------------------------------------------------------------------

**What is NOT stored:** the notification body, the OTP value, the
recovery token, the password. Only metadata.

**Note:** Brevo (the SMTP provider) receives the email body. Brevo's own
retention policy applies. This is a third-party data processor. See
"Third parties" below.

### 6. Audit data (`audit.audit_log_entry`)

  -----------------------------------------------------------------------
Field             Purpose           Sensitivity       Retention
  ----------------- ----------------- ----------------- -----------------
`event_id`,       Audit trail       Personal          Retain for
`actor_id`,                         identifiers       compliance period
`actor_role`                                          (typically 5
years)

`action_type`,    What happened     Low               Same
`target_id`

`reason`          Why (for admin    Low               Same
actions)

`metadata`        Additional        **Reviewed per    Same
context           event type** ---  
must not contain  
vote data

`occurred_at`     Timing            Low               Same
-----------------------------------------------------------------------

**`metadata` review checklist:** For each `AuditActionType`, verify that
the `metadata` map never contains: - Vote selections or ballot tokens. -
Plaintext OTPs, passwords, or recovery tokens. - Full biometric data
(selfie bytes, facial feature vectors). - Free-form voter input (a
"reason" field is reviewed, not stored raw).

Currently, this is enforced by code review, not automated tests.
Documented as a gap.

### 7. Election data (`election.*`)

Public, not personal data. `election_cycle`, `office`, `party`,
`candidate`. Retained indefinitely for audit.

### 8. What is NOT collected anywhere

The system deliberately does **not** collect:

-   IP addresses (of voters or admins).
-   Geolocation (GPS or IP-derived).
-   Browser or device fingerprints beyond the client-supplied
    `device_id`.
-   Government identifiers (no NIN, driver's license, passport).
-   Phone numbers (SMS is planned but not implemented; if added, the
    number would be collected).
-   Full legal name in `voter_profile` (the full name is in `identity`,
    not in `voter`).
-   Financial data, health data, or any other category of sensitive
    personal data.

This is an ongoing discipline, not a one-time decision. Any future
feature that collects a new field must be added to this inventory first.

## Third parties

  -----------------------------------------------------------------------
Third party       What is shared    Why               Retention policy
  ----------------- ----------------- ----------------- -----------------
**Brevo** (SMTP)  Email recipient,  Send              Brevo retains per
subject, body     transactional     its own policy
emails            (up to 30 days)

**Docker Hub**    Pull requests for Pull base images  Docker Hub
images                              retains per its
own policy
(aggregate, not
personal)

**Maven Central** Dependency        Build             Aggregate
downloads
  -----------------------------------------------------------------------

**No third party receives voter identity, vote data, or audit data.**
Brevo receives the *content* of notification emails (OTPs, recovery
links). It does not receive the AIN, the voter profile, or any vote
data.

## Data subject rights (NDPA checklist)

Under NDPA 2023, a data subject has: - Right to be informed about data
collection. - Right of access. - Right to rectification. - Right to
erasure (with exceptions). - Right to restrict processing. - Right to
data portability. - Right to object to processing.

This system currently **does not** implement a data-subject-facing UI
for any of these rights. All requests would have to go through the
operator manually.

### Deletion procedure (manual, current)

To delete a data subject's data, follow these steps. Confirm the
database names and relationships in the actual deployment before running
any destructive SQL.

1.  **Delete the authentication account and sessions.**

    ``` sql
    DELETE FROM device_session WHERE user_id = '<uuid>';
    DELETE FROM user_account WHERE id = '<uuid>';
    ```

    This removes the login credential and sessions for that user. OTPs
    should also be deleted or allowed to expire according to the
    authentication implementation.

2.  **Delete the voter profile and ballot-status records.**

    ``` sql
    DELETE FROM voter_ballot_status WHERE voter_id = '<uuid>';
    DELETE FROM voter_profile WHERE user_id = '<uuid>';
    ```

3.  **Delete the identity registration.**

    ``` sql
    DELETE FROM identity_registration
    WHERE app_identity_number = '<ain>';
    ```

4.  **Delete the selfie file.**

    Delete the file referred to by `selfie_ref` from storage. This is
    currently a manual step because the system has no code path to
    delete the file.

5.  **Delete notification logs.**

    ``` sql
    DELETE FROM notification_log WHERE recipient = '<email>';
    ```

#### Records that should not be deleted by this procedure

-   `votes`: no voter identity is stored with the vote; deleting vote
    ciphertext would break tally verification.
-   `tally_entry`: retained as an audit record.
-   `audit_log_entry`: append-only record retained for the applicable
    compliance period.
-   `candidate`, `election_cycle`, `office`, and `party`: public
    election data.

The audit log retains the fact that the voter existed through past
`actor_id` values even after the account is deleted. The documented
design is to leave the UUID in the audit record while removing the link
to the actual person. This retention approach should be reviewed with
qualified legal advice before real-world use.

#### Verify deletion

After manual deletion, verify that the relevant records are gone:

``` sql
SELECT * FROM identity_registration
WHERE app_identity_number = '<ain>';

SELECT * FROM user_account
WHERE app_identity_number = '<ain>';

SELECT * FROM voter_profile
WHERE app_identity_number = '<ain>';
```

All three queries should return zero rows. Adapt table names and
relationships to the actual schema before executing them.

## Data retention summary

  -----------------------------------------------------------------------
Category                Retention period        Automatic cleanup?
  ----------------------- ----------------------- -----------------------
Identity registration   Until deletion request  No

Selfie file             Should be deleted after No --- manual
review

Auth account            Until deletion request  No

Session                 Until revocation or     Yes --- session cleanup
expiry                  on logout

OTP                     5 minutes               Yes --- TTL

Recovery request        Until completion or     No
cancellation

Voter profile           Until deletion request  No

`voter_ballot_status`   Until election closure  No --- manual
and audit period

`votes`                 Indefinite for audit,   No
subject to the          
documented retention    
decision

`processed_ballots`     Until election closure  No --- manual

Notification log        Recommended 90 days     No

Audit log               Compliance period,      No
typically 5+ years

Election data           Indefinite              Not applicable ---
public data
  -----------------------------------------------------------------------

Only OTP and session data have automatic cleanup described in this
document. Everything else requires manual retention management. This is
a documented gap.

## Nigeria Data Protection Act 2023 (NDPA) checklist

This checklist supports a future review. It is **not** a claim of
compliance.

  -----------------------------------------------------------------------------
NDPA requirement        Status                  Notes
  ----------------------- ----------------------- -----------------------------
Lawful basis for        Not documented          For this personal project,
processing                                      determine the appropriate
basis, such as consent or
legitimate interest, with
qualified advice.

Privacy notice          Not implemented         No privacy policy is
published                                       currently visible to users.

Data subject rights     Manual only             See the deletion procedure
implemented                                     above; there is no
user-facing rights interface.

Data protection officer Marked N/A in the       The project is personal; do
designated              source                  not treat this as a
compliance determination.

Breach notification     Not documented          `docs/incident-response.md`
procedure                                       is planned.

Data processing         Not documented          Brevo's DPA should be
agreement with third                            reviewed and explicitly
parties                                         addressed.

Cross-border transfer   Not addressed           Brevo is an EU company; data
controls                                        may leave Nigeria.

Security controls (Art. Partial                 Password hashing, TLS in
39)                                             production (not local
                                                development), and role-based
                                                access are described. Selfie
                                                files are not encrypted at
                                                rest.

Retention schedule      Documented here         This document records the
documented                                      proposed schedule.

Deletion procedure      Documented here; manual The procedure is not
documented                                      automated.
  -----------------------------------------------------------------------------

## Recommendations

Priorities for a future development pass:

1.  **Implement automated account deletion.** Add a `DELETE /auth/me`
    endpoint that removes the user's account, profile, and identity in
    one operation, with an audit event and appropriate transaction
    handling.
2.  **Encrypt selfie files at rest.** Use per-file envelope encryption
    or an object store with server-side encryption, such as S3 SSE-KMS.
3.  **Automate notification-log retention.** Add a scheduled job to
    delete `notification_log` rows older than 90 days.
4.  **Publish a privacy notice.** Make it available at a predictable
    path such as `/privacy`, describing the data inventory and user
    rights.
5.  **Address Brevo's data-processing terms.** Review and document the
    applicable Data Processing Agreement.
6.  **Automate audit-metadata sanitization.** Add tests for each
    `AuditActionType` that fail when metadata contains sensitive
    patterns such as passwords, OTPs, or ciphertext.
7.  **Automate selfie-file retention.** Delete selfie files a defined
    number of days after manual review is completed.

None of these recommendations is implemented according to the source
document; they are recorded as future work.

## What this document does not say

-   It does not claim compliance with the NDPA.
-   It does not enumerate every possible legal requirement in every
    jurisdiction.
-   It does not replace a legal review by a qualified professional.
-   It does not cover the future React Native client's on-device data.

If this system is intended for use with real voters, obtain a legal
review before any election.

------------------------------------------------------------------------

## Important implementation note

This document describes the system's stated design and known gaps.
Confirm schema names, deletion dependencies, retention periods,
third-party processing terms, and applicable legal obligations against
the implemented system before using these procedures operationally.

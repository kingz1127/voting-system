# Backup and Restore

**Last updated:** Batch 11.3

How to back up and restore the nine PostgreSQL databases, the Redis session store, and the Kafka event log. Includes a restore drill procedure that should be run before any real election.

**This procedure is a manual runbook, not automated.** For a personal project, that's acceptable. For any use with real voters, backup automation and monitoring are mandatory.

## What needs backing up

| Component | Data | Frequency | Criticality |
|---|---|---|---|
| **PostgreSQL** | 9 databases: identity, auth, election, candidate, voter, ballot, tally, notification, audit | Daily during an election; weekly otherwise | **Critical** — losing votes or tally is unrecoverable |
| **Redis** | Sessions, OTP codes, rate-limit counters | Not needed — ephemeral | **Low** — losing sessions only forces re-login |
| **Kafka** | Event log (`vote.cast`, `tally.updated`, etc.) | Daily during an election | **High** — losing `vote.cast` events before tally processes them breaks the pipeline |
| **`.env`** | All secrets (AES key, JWT key, DB password) | On every change | **Critical** — losing the AES key makes all votes permanently undecryptable |
| **Docker images** | Built `voting/*:dev` images | On every rebuild | **Medium** — reproducible from source, but rebuilding takes time |

**The AES key is the single most important item to back up.** Without it, the `votes.encrypted_choice` ciphertext is unreadable forever. There is no recovery path. Back it up separately from the database so a breach of one doesn't compromise the other.

## PostgreSQL backup

### Logical backup — `pg_dump`

Per database:

```cmd
docker exec votingapp-postgres pg_dump -U postgres -d identity -Fc -f /tmp/identity.dump
docker exec votingapp-postgres pg_dump -U postgres -d auth -Fc -f /tmp/auth.dump
docker exec votingapp-postgres pg_dump -U postgres -d election -Fc -f /tmp/election.dump
docker exec votingapp-postgres pg_dump -U postgres -d candidate -Fc -f /tmp/candidate.dump
docker exec votingapp-postgres pg_dump -U postgres -d voter -Fc -f /tmp/voter.dump
docker exec votingapp-postgres pg_dump -U postgres -d ballot -Fc -f /tmp/ballot.dump
docker exec votingapp-postgres pg_dump -U postgres -d tally -Fc -f /tmp/tally.dump
docker exec votingapp-postgres pg_dump -U postgres -d notification -Fc -f /tmp/notification.dump
docker exec votingapp-postgres pg_dump -U postgres -d audit -Fc -f /tmp/audit.dump
```

`-Fc` is custom format — compressed and suitable for selective restoration. `-Fp` (plain) is also possible, but produces a large text file and cannot restore a single table selectively using `pg_restore`.

Then copy the files out of the container:

```cmd
docker cp votingapp-postgres:/tmp/identity.dump ./backups/identity.dump
:: Repeat for each database
```

Or back up all databases at once from the host:

```cmd
mkdir backups
docker exec votingapp-postgres pg_dumpall -U postgres -c > backups/all.sql
```

`pg_dumpall` is simpler but less flexible — it produces one large SQL file that is generally restored as a whole. The per-database `pg_dump -Fc` approach is preferred when you may need to restore a single database, such as restoring only the tally database after corruption.

### Full backup script (Windows)

```bat
@echo off
set BACKUP_DIR=backups\%DATE:~-4%-%DATE:~4,2%-%DATE:~7,2%
mkdir "%BACKUP_DIR%"

for %%d in (identity auth election candidate voter ballot tally notification audit) do (
    echo Backing up %%d...
    docker exec votingapp-postgres pg_dump -U postgres -d %%d -Fc -f /tmp/%%d.dump
    docker cp votingapp-postgres:/tmp/%%d.dump "%BACKUP_DIR%\%%d.dump"
)

copy .env "%BACKUP_DIR%\.env.backup"
echo.
echo Backup complete: %BACKUP_DIR%
```

**Important:** `DATE` formatting varies by Windows locale. If the script fails on `mkdir`, adjust the date extraction for your locale or use PowerShell (below).

### PowerShell alternative

```powershell
$Date = Get-Date -Format "yyyy-MM-dd"
$BackupDir = "backups\$Date"
New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null

$Databases = @("identity","auth","election","candidate","voter","ballot","tally","notification","audit")
foreach ($db in $Databases) {
    Write-Host "Backing up $db..."
    docker exec votingapp-postgres pg_dump -U postgres -d $db -Fc -f "/tmp/$db.dump"
    docker cp "votingapp-postgres:/tmp/$db.dump" "$BackupDir/$db.dump"
}

Copy-Item ".env" "$BackupDir/.env.backup"
Write-Host "Backup complete: $BackupDir"
```

**Security note:** These example scripts copy `.env` into the backup directory. Protect that directory as sensitive data because `.env` contains cryptographic keys and passwords. Store the secrets backup separately from database backups in encrypted storage.

## PostgreSQL restore

### Full restore (all databases, from `pg_dumpall`)

This requires a fresh Postgres container. Existing databases may conflict.

```cmd
:: Stop the stack
docker compose down

:: Wipe the Postgres volume (DESTRUCTIVE)
docker compose down -v

:: Start only Postgres
docker compose up -d postgres

:: Wait for it to be healthy
docker compose ps

:: Restore
docker exec -i votingapp-postgres psql -U postgres < backups/all.sql
```

**Warning:** `docker compose down -v` deletes named volumes for the Compose project, not just PostgreSQL data. Back up anything you need before running it.

### Per-database restore (from `pg_dump -Fc`)

The target database must exist and be empty. If it contains data, drop and recreate it first:

```cmd
:: Drop and recreate the database
docker exec votingapp-postgres psql -U postgres -c "DROP DATABASE IF EXISTS ballot;"
docker exec votingapp-postgres psql -U postgres -c "CREATE DATABASE ballot;"

:: Copy the dump into the container
docker cp backups/ballot.dump votingapp-postgres:/tmp/ballot.dump

:: Restore
docker exec votingapp-postgres pg_restore -U postgres -d ballot -c /tmp/ballot.dump
```

`-c` means "clean" — drop existing objects before restoring. Use it for a clean restore. Omit `-c` when restoring into an empty database.

If the restore fails with `"database is being accessed by other users"`, stop the services that use that database first:

```cmd
docker compose stop ballot-service

:: Run the restore

docker compose up -d ballot-service
```

## Kafka backup

Kafka's `vote.cast` topic is the input to `tally-service`. If a vote is cast but tally hasn't processed it yet, and Kafka is lost, the vote is lost.

### What to back up

The topic that matters most is `vote.cast`. The `processed_ballots` table in the tally database records which ballot tokens have been processed — this is the checkpoint. If `processed_ballots` has token X, then the Kafka `vote.cast` event for token X has been counted.

The safe state is that Kafka's backlog is empty, or all backlog events have already been counted and their tokens are in `processed_ballots`.

### Kafka backup approach

There is no simple `kafka-dump` equivalent. Options:

**Docker volume backup (recommended):** Snapshot the entire Kafka data directory while Kafka is stopped.

```cmd
docker compose stop kafka
docker run --rm -v votingapp_kafkadata:/data -v "%CD%/backups:/backup" alpine tar czf /backup/kafkadata-<date>.tar.gz -C /data .
docker compose start kafka
```

**Topic export to JSON via a consumer:** Write a script that consumes `vote.cast` from offset 0 to the end and dumps each message to a file. Restore by replaying the file as a producer.

This is complex and error-prone. For this project, the volume backup is preferred.

### Restore

Stop Kafka, extract the tarball into the volume, then restart:

```cmd
docker compose stop kafka
docker run --rm -v votingapp_kafkadata:/data -v "%CD%/backups:/backup" alpine sh -c "rm -rf /data/* && tar xzf /backup/kafkadata-<date>.tar.gz -C /data"
docker compose start kafka
```

After restore, verify `vote.cast` offsets:

```cmd
docker exec votingapp-kafka /opt/kafka/bin/kafka-run-class.sh kafka.tools.GetOffsetShell ^
  --bootstrap-server localhost:9092 --topic vote.cast
```

The offset should match what it was at backup time.

**Important:** A volume snapshot is not a substitute for a consistency strategy. Stop Kafka before taking or restoring the snapshot, and coordinate the backup with the PostgreSQL tally checkpoint. Otherwise, restoring Kafka and PostgreSQL from different points in time may result in missed or replayed events. Verify event-processing idempotency before resuming processing.

## Redis backup

Redis data is not critical. It holds:

- `device_session` — session tokens; losing them forces re-login (annoying but recoverable).
- `otp_code` — OTP codes; losing them forces users to request new codes (rare).
- Rate-limit counters — losing them resets counters (minor).

No backup is required for a demo. If you want one anyway:

```cmd
docker exec votingapp-redis redis-cli BGSAVE
docker cp votingapp-redis:/data/dump.rdb ./backups/redis-dump.rdb
```

Restore by copying the file back into a fresh container and restarting Redis.

## `.env` backup (critical)

The `.env` file contains:

- `POSTGRES_PASSWORD` — if lost, restoring access may require recreating the database environment or resetting credentials.
- `JWT_SIGNING_KEY` — if lost, all tokens signed with the old key become invalid; users must log in again.
- `BALLOT_AES_KEY` / `TALLY_AES_KEY` — if lost, **all votes encrypted with the affected key may become permanently undecryptable**.

Back up `.env` separately from the database. A breach of the `.env` backup containing the AES key combined with a breach of the database containing ciphertext could expose the encrypted vote choices.

### Recommended storage

- **Encrypted:** For example, a password manager's encrypted vault.
- **Separate location from database backups:** Not the same S3 bucket or external drive without independent access controls and encryption.
- **Multiple copies:** Losing this file may be unrecoverable if there is no key recovery mechanism.

For a personal project, a password manager entry is sufficient. For production, use a secrets manager such as Vault or AWS Secrets Manager with audit logging.

## Backup retention

Recommended schedule for a demo project:

| Data | Retention | Frequency |
|---|---|---|
| PostgreSQL (all 9 databases) | Last 7 daily backups | Daily at midnight |
| PostgreSQL — tally and ballot | Last 30 daily backups | Daily and before any manual database change |
| Kafka volume | Last 3 daily backups | Daily during an election |
| `.env` | Every version ever | On every change; it is Git-ignored, so use a password manager |
| Docker images | Last working version | On every rebuild |
| Audit database | Retain full history | Daily and never delete |

After election close, take a final backup of tally, ballot, and audit and store it separately. This is the record of the election. Retain it for at least the audit period — typically five years, depending on jurisdiction.

## Restore drill — mandatory before any real election

A backup that has never been restored is not a backup. Run this drill on a separate machine or a fresh Docker Desktop installation.

### Drill procedure

1. Take a full backup on the current stack using the scripts above.
2. On a different machine or a fresh Docker Desktop installation, clone the repository.
3. Copy `backups/` and `.env.backup` into the `backend/` directory.
4. Restore `.env`:

   ```cmd
   copy backups\<date>\.env.backup .env
   ```

5. Start Postgres only:

   ```cmd
   docker compose up -d postgres
   ```

6. Restore each database. For example:

   ```cmd
   docker exec votingapp-postgres psql -U postgres -c "CREATE DATABASE identity;"
   docker cp backups\<date>\identity.dump votingapp-postgres:/tmp/identity.dump
   docker exec votingapp-postgres pg_restore -U postgres -d identity /tmp/identity.dump

   :: Repeat for each of the 9 databases
   ```

7. Start the full stack:

   ```cmd
   docker compose up -d
   ```

8. Verify:

    - All 14 containers reach `(healthy)`.
    - `curl http://localhost:8080/audit -H "Authorization: Bearer <superadmin-token>"` returns the audit entries from before the backup.
    - Query `tally_entry` and compare counts with a snapshot taken before the backup.
    - Try to decrypt a known vote using the restored AES key and verify that the plaintext matches.

### Drill checklist

- [ ] Restore from backup succeeds on a fresh environment.
- [ ] All 14 containers are healthy.
- [ ] Super Admin login works (password hash restored).
- [ ] Audit log shows historical entries.
- [ ] Tally counts match the pre-backup snapshot.
- [ ] AES key decrypts a known vote.
- [ ] No `UnknownHostException` or `Connection refused` errors appear in logs.

If any check fails, the backup is not reliable. Fix the problem and repeat the drill.

**This drill has not been run for this project.** It is documented as a gap. For any real election use, run the drill and record the result before proceeding.

## Disaster recovery scenarios

### Scenario 1 — PostgreSQL volume corrupted

**Recovery:**

1. Stop the stack: `docker compose down`.
2. Remove the corrupted volume: `docker volume rm votingapp_pgdata`.
3. Start Postgres only: `docker compose up -d postgres`.
4. Restore each database from the last backup.
5. Start the rest of the stack: `docker compose up -d`.

**Data loss:** Anything written since the last backup.

### Scenario 2 — Tally hash chain broken (someone modified a row)

**Detection:** `GET /tally/{officeId}/export` verifier reports a chain break.

**Recovery:**

1. Identify the affected election and office.
2. Restore the tally database from the last known-good backup taken before the modification.
3. Re-process `vote.cast` events from Kafka for that election, replaying from the offset recorded in `processed_ballots`.
4. Verify that the chain is intact after re-processing.

This requires Kafka to retain the events. If Kafka has purged them (default seven-day retention), recovery may not be possible.

### Scenario 3 — AES key lost

**Recovery:** None if no secure key copy exists. All votes encrypted with that key are permanently undecryptable. The tally may still be readable if counts are stored separately in plaintext, but individual votes cannot be verified.

**Mitigation:** The `.env` backup is the only protection described by this runbook. Back it up securely and verify that it can be retrieved.

### Scenario 4 — A vote is lost between ballot-service and Kafka

**Detection:** The outbox row for that vote is marked `sent_at = NULL` indefinitely.

**Recovery:** The outbox publisher should keep retrying. If Kafka is up, the event may eventually publish. If Kafka is permanently lost, the vote event may not be recoverable from Kafka — but the vote should still exist in the database and its outbox row, assuming the database transaction committed successfully.

Restarting the publisher:

```cmd
docker compose restart ballot-service
```

The publisher thread resumes polling.

### Scenario 5 — Entire Docker host lost

**Recovery:**

1. Set up Docker Desktop on a new machine.
2. Clone the repository.
3. Restore `.env` from the secure backup.
4. Build images: `docker compose build <each service>`.
5. Restore PostgreSQL from the last full backup.
6. Restore the Kafka volume from the last backup.
7. Start the stack.
8. Run the restore-drill verification.

**Estimated recovery time:** 2–4 hours, depending on image rebuild time and backup size.

## Automation recommendations

For a production deployment:

- Run `pg_dump` to S3/GCS daily with a retention policy (e.g., S3 lifecycle rules: keep 7 daily, 4 weekly, 12 monthly).
- Encrypt backups at rest with a key separate from the AES key used for votes.
- Verify backups nightly by restoring into a scratch database and running a checksum.
- Alert if a backup fails — silent backup failure is worse than no backup.
- Test the restore drill quarterly and record the result.
- Back up `.env` to a secrets manager with the ability to audit access.

None of this is implemented. It is the gap between a demo and a real system.

## What this document does NOT cover

- **Point-in-time recovery:** PostgreSQL WAL archiving is not configured.
- **Cross-region replication:** The deployment is single-host.
- **Encryption of backups at rest:** Backups are plaintext files on disk unless separately encrypted.
- **Backup of Docker images themselves:** Images are rebuildable from source.

For a personal project, the manual backup procedure above is sufficient for development and demonstration. For anything else, use managed services (RDS, ElastiCache, MSK) with their built-in backup features and appropriate recovery planning.

## Summary

| Task | Command |
|---|---|
| Back up all databases | See the PowerShell script above |
| Back up `.env` | Copy to a password manager |
| Back up Kafka | Snapshot the volume while Kafka is stopped |
| Restore one database | `pg_restore -U postgres -d <db> /tmp/<db>.dump` |
| Verify backup | Restore to a fresh machine and run the drill checklist |
| Most critical file | `.env` (contains the AES key) — losing it may make encrypted votes permanently unreadable |

**Run the restore drill before any real election. A backup that has never been restored is not a backup.**

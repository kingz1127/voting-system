# Docker Guide

**Last updated:** Batch 11.2

How the Docker Compose stack works, why the Dockerfiles are structured the way they are, and what to do when things go wrong. This is the operational companion to `docs/local-development.md` — that one tells you *how to run it*, this one tells you *how it's built and how to debug it*.

## What runs

`backend/docker-compose.yml` defines **14 containers** on a single Docker network (`votingapp_voting-net`):

| Container | Image | Host port | Role |
|---|---|---|---|
| `votingapp-postgres` | `postgres:16-alpine` | 5432 | All 9 service databases |
| `votingapp-redis` | `redis:7-alpine` | 6379 | Sessions, rate limits, OTP |
| `votingapp-kafka` | `apache/kafka:3.9.0` | 9092, 29092 | Event bus (KRaft) |
| `votingapp-identity` | `voting/identity-service:dev` | 8082 | App Identity Numbers |
| `votingapp-auth` | `voting/auth-service:dev` | 8083 | Login, JWT, OTP, recovery |
| `votingapp-election` | `voting/election-service:dev` | 8084 | Election cycles, offices |
| `votingapp-candidate` | `voting/candidate-service:dev` | 8085 | Candidate approval |
| `votingapp-voter` | `voting/voter-service:dev` | 8086 | Voter profiles, verification |
| `votingapp-ballot` | `voting/ballot-service:dev` | 8087 | Vote casting, encryption |
| `votingapp-tally` | `voting/tally-service:dev` | 8088 | Counting, hash chain |
| `votingapp-live-results` | `voting/live-results-service:dev` | 8089 | WebSocket aggregate |
| `votingapp-notification` | `voting/notification-service:dev` | 8090 | Email (Brevo) |
| `votingapp-audit` | `voting/audit-service:dev` | 8091 | Append-only audit log |
| `votingapp-gateway` | `voting/api-gateway:dev` | 8080 | Single entry point |

## Why the Dockerfiles look the way they do

Every service Dockerfile follows the same structure. Understanding why each part is there prevents accidental breakage.

### The 12-POM `COPY` block

```dockerfile
COPY pom.xml ./
COPY votingapp-common/ votingapp-common/
COPY api-gateway/pom.xml            api-gateway/pom.xml
COPY identity-service/pom.xml       identity-service/pom.xml
COPY auth-service/pom.xml           auth-service/pom.xml
COPY voter-service/pom.xml          voter-service/pom.xml
COPY election-service/pom.xml       election-service/pom.xml
COPY candidate-service/pom.xml      candidate-service/pom.xml
COPY ballot-service/pom.xml         ballot-service/pom.xml
COPY tally-service/pom.xml          tally-service/pom.xml
COPY live-results-service/pom.xml   live-results-service/pom.xml
COPY notification-service/pom.xml   notification-service/pom.xml
COPY audit-service/pom.xml          audit-service/pom.xml
```

**Why all 12?** Maven reads the parent POM (`pom.xml`), which declares `<modules>`. If any declared module's POM is missing on disk, Maven fails with `"Child module does not exist."` The 12 `COPY` lines make every declared module present in the build context.

**Why this matters:** If you add a new module to the root `pom.xml`, you must also add a `COPY <module>/pom.xml <module>/pom.xml` line to every Dockerfile. Otherwise, all services fail to build.

### The `dependency:go-offline` line — removed

Early Dockerfiles had:

```dockerfile
RUN mvn -B -q -pl identity-service -am dependency:go-offline
```

This was removed because:

- `go-offline` resolves Maven's entire plugin tree (Doxia, Flexmark, Jetty, Plexus) in addition to your dependencies. That's approximately 60 artifacts you don't need for `package`.
- On a flaky network, this fails. A single dropped connection kills the whole build.
- `mvn package` downloads exactly what's needed. The extra caching layer wasn't worth the failure mode.

If you re-add `go-offline` for a fresh build, be aware it will take 5–8 minutes per service on a cold cache.

### The runtime stage

```dockerfile
FROM eclipse-temurin:17-jre-jammy
RUN groupadd -r app && useradd -r -g app app
WORKDIR /app
COPY --from=build /workspace/identity-service/target/*.jar app.jar
USER app
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

**Why `eclipse-temurin:17-jre-jammy` and not `-alpine`?** Alpine uses musl libc. Some Java libraries (Netty, Lettuce) have native code paths that behave differently on musl. Jammy (Ubuntu 22.04 base) uses glibc — the same as the Maven build image. This avoids surprises.

**Why `USER app`?** Running as non-root. A container compromise gives the attacker a limited user, not root. This is standard security practice.

**Why `EXPOSE`?** Documentation only — Docker doesn't enforce it. But it tells a reader, Kubernetes manifests, and `docker inspect` what port the service listens on.

**Why `ENTRYPOINT ["java", "-jar", "/app/app.jar"]`?** JSON array form is required for proper signal handling. If you use `ENTRYPOINT java -jar app.jar` (shell form), Docker wraps it in `/bin/sh -c`, and SIGTERM goes to the shell, not Java. The container won't shut down gracefully.

If this line is missing, the container inherits the base image's default entrypoint — which for `maven:3.9-eclipse-temurin-17` is Maven. The container then tries to run Maven with no arguments, fails with `"No goals have been specified,"` and exits. This was a real bug during Batch 10.2 — six services had no runtime stage after a copy-paste error.

### The healthcheck design

Every service has a healthcheck:

```yaml
healthcheck:
  test: ["CMD-SHELL", "wget -qO- http://localhost:${IDENTITY_PORT}/actuator/health | grep -q '\"status\":\"UP\"' || exit 1"]
  interval: 10s
  timeout: 5s
  retries: 20
  start_period: 60s
```

What each field means:

- `test` — the command. Uses `wget` (available in `eclipse-temurin:17-jre-jammy`) to fetch `/actuator/health` and greps for `"status":"UP"`.
- `interval` — how often to probe, once the service is up.
- `timeout` — how long a single probe may take before it's considered failed.
- `retries` — how many consecutive failures before marking the container unhealthy.
- `start_period` — grace period during which failures don't count. This allows Spring Boot's 60–90-second startup without triggering the retry counter.

Kafka uses a different healthcheck:

```yaml
healthcheck:
  test: ["CMD-SHELL", "bash -c '</dev/tcp/localhost/9092' || exit 1"]
  interval: 10s
  timeout: 5s
  retries: 12
  start_period: 30s
```

**Why a Bash TCP probe instead of `kafka-topics.sh`?** The `kafka-topics.sh` command forks a JVM on every check. Under load (four parallel Maven builds during Batch 10.3), the JVM fork could take more than 10 seconds and time out, marking a healthy broker as unhealthy. `bash -c '</dev/tcp/localhost/9092'` opens a TCP socket directly — instant, with no JVM.

If you see `(health: starting)` for more than 2 minutes, the service is stuck in startup. Check:

```bash
docker compose logs <service> --tail 60
```

### `depends_on: condition: service_healthy`

Every service block depends on the services it needs:

```yaml
depends_on:
  postgres:         { condition: service_healthy }
  redis:            { condition: service_healthy }
  kafka:            { condition: service_healthy }
  identity-service: { condition: service_healthy }
```

**What this does:** Compose waits for the named service to be healthy before creating the dependent container. Without this, a Spring Boot service could start before Postgres is accepting connections, crash-loop, and restart — eventually succeeding after Postgres is up, but wasting 60–90 seconds.

Startup order enforced by Compose:

```text
postgres, redis, kafka
  ↓ (all healthy)
identity-service
  ↓ (healthy)
auth-service, election-service, voter-service
  ↓ (healthy)
candidate-service (needs auth + election)
ballot-service (needs voter + election)
  ↓ (healthy)
tally-service (needs election)
live-results-service (needs tally)
  ↓ (healthy)
notification-service, audit-service (no service deps, only infra)
  ↓ (all healthy)
api-gateway (needs all)
```

Full startup time: **4–6 minutes on first run**. Subsequent runs: approximately **2 minutes**, because Postgres, Redis, and Kafka stay running (`docker compose up -d` doesn't restart healthy containers).

## Environment variable flow

Docker Compose reads `.env` and substitutes `${VAR}` in the Compose file. Each service's `environment:` block passes a subset of variables into the container. Spring Boot reads them via `${VAR:default}` in `application.yml`.

The critical chain for a working service:

```text
.env                       ← you edit this
  ↓ docker compose reads
docker-compose.yml         ← ${IDENTITY_PORT} etc.
  ↓ passes into container env
Container's environment    ← IDENTITY_PORT=8082 etc.
  ↓ Spring Boot reads at startup
application.yml            ← server.port: ${IDENTITY_PORT:8082}
  ↓
Tomcat binds 8082          ← the port
```

If any link in this chain is broken, the service can fail. The most common break: `.env` uses `IDENTITY_SERVER_PORT` but `application.yml` reads `IDENTITY_PORT`. The service then falls back to the default (8082) — which might work, but the healthcheck will fail if the port doesn't match.

**Diagnostic:** If a service won't start, check what environment variables it actually received:

```bash
docker exec votingapp-<service> env | findstr "IDENTITY_PORT\|IDENTITY_DB"
```

If the expected variable is missing, `.env` or `docker-compose.yml` has a typo.

## Build strategies

### Building one service

```bash
docker compose build auth-service
```

Time: approximately 5–8 minutes on a cold Maven cache, 1–2 minutes on a warm cache (the `COPY pom.xml` steps are cached).

What's cached:

- Base image layers (Maven image, JRE image) — cached once and used by all builds.
- `COPY <module>/pom.xml` steps — cached per file and shared between all services that copy the same POM.
- `dependency:go-offline` — removed, so nothing here.
- `COPY <module>/src/` — cached only if the source hasn't changed.
- `mvn package` — re-runs when `src/` changes.

### Building multiple services

Do not build multiple services in one command:

```bash
# THIS WILL FAIL ON A MACHINE WITH < 8 GiB DOCKER MEMORY
docker compose build auth-service election-service ballot-service tally-service
```

Four Maven JVMs in parallel use approximately 3.2 GB. On a machine with Docker's default ~3.7 GB limit, the OOM killer may terminate one of them. The error is `cannot allocate memory` or `process killed`.

Build sequentially:

```bash
docker compose build auth-service
docker compose build election-service
docker compose build ballot-service
docker compose build tally-service
```

Or use the loop form:

```bash
for svc in auth-service election-service ballot-service tally-service; do
    docker compose build "$svc"
done
```

Alternative: increase Docker Desktop memory to 8+ GiB and build in parallel. The Docker daemon's parallel build scheduler uses up to N workers, where N = memory / 1 GB. With 8 GiB, 4–6 services can build in parallel.

## `docker compose down` vs `down -v`

### `docker compose down`

- Stops and removes containers.
- Removes the network.
- Keeps named volumes (`pgdata`, `redisdata`, `kafkadata`).
- Keeps images.
- On the next `up -d`, all data is preserved.

### `docker compose down -v`

Same as above, plus:

- Removes named volumes — Postgres data, Redis snapshots, and Kafka logs are gone.
- On the next `up -d`, all services start with empty databases and Flyway runs migrations again.

**Use `down -v` when:**

- You want a truly clean slate (e.g., before demonstrating a fresh install).
- You changed the Postgres initialization script, which only runs on first initialization.
- You want to reset all test data.

**Never use `down -v` when:**

- You have real voter data.
- You're in the middle of an election.
- You haven't backed up your data.

## Volume inspection

The three named volumes:

```bash
docker volume ls | findstr votingapp
```

Expected output:

```text
votingapp_pgdata
votingapp_redisdata
votingapp_kafkadata
```

Inspect Postgres data size:

```bash
docker exec votingapp-postgres du -sh /var/lib/postgresql/data
```

Back up Postgres without stopping the container:

```bash
docker exec votingapp-postgres pg_dumpall -U postgres > backup-<date>.sql
```

Restore:

```bash
docker exec -i votingapp-postgres psql -U postgres < backup-<date>.sql
```

This requires a fresh container or explicit removal of existing databases.

## Common Docker failures and fixes

### Port already allocated

```text
Error response from daemon: Bind for 0.0.0.0:8080 failed: port is already allocated
```

Something else is using port 8080. Find it:

```bash
netstat -ano | findstr :8080
tasklist /FI "PID eq <pid>"
```

Common culprits:

- IIS (Windows) — often on ports 80/443, sometimes 8080.
- Another Docker container — check `docker ps`.
- `ScpTrayApp.exe` — on port 8085.
- A leftover Java process — from a previous IntelliJ run.

**Fix:** Stop the process, or remap the host port in `docker-compose.yml`:

```yaml
ports:
  - "18080:8080"   # host:container
```

The container still listens on 8080; only the host-side port changes.

### No security protocol defined for listener CONTROLLER

Kafka fails to start because `.env` is missing `CONTROLLER:PLAINTEXT`.

Incorrect:

```dotenv
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT
```

Correct:

```dotenv
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT,CONTROLLER:PLAINTEXT
```

Fix and restart:

```bash
docker compose up -d kafka
```

### `.env: unexpected character ; in variable name`

`.env` has a line starting with `;` (semicolon). Only `#` is a comment marker. Fix this by removing the semicolon line or changing it to `#`.

### `dependency failed to start: container X is unhealthy`

A dependency didn't become healthy. Check its logs:

```bash
docker compose logs <dependency> --tail 60
```

Common causes:

- **Postgres:** Bad password in `.env`, or the port is already allocated (local Postgres conflict).
- **Redis:** Port conflict.
- **Kafka:** Listener configuration error (see above).
- **Identity service:** Database connection failed, or the database doesn't exist (the initialization script didn't run).

### `No such container: <id>`

Compose's state has a stale reference from an interrupted `down`. Fix:

```bash
docker compose down
# Restart Docker Desktop (tray icon → Restart)
docker compose up -d
```

Alternatively:

```bash
docker compose down --remove-orphans && docker compose up -d
```

This is a known Docker Desktop race condition. It happens when `down` and `up` overlap. Avoid running `down -v` and `up -d` in rapid succession.

### Container is `(healthy)` but `curl localhost:<port>` returns HTTP/0.9 or Empty reply

A non-Docker process is occupying the host port. The Docker container is fine — the host-side `curl` is hitting the wrong process. Check:

```bash
netstat -ano | findstr :<port>
tasklist /FI "PID eq <pid>"
```

If the PID is `com.docker.backend.exe`, the Docker proxy is fine. If it's anything else, that process may be intercepting the connection. Common examples are port 8085 (`ScpTrayApp.exe`) and port 8080 (IIS).

**Workaround:** Use `docker exec` to test from inside the container:

```bash
docker exec votingapp-<svc> wget -qO- http://localhost:<port>/actuator/health
```

This bypasses the host port entirely.

### `ImagePullBackOff` in Kubernetes

If you're using Docker Desktop Kubernetes (Batch 10.5), a local image may not be found. The Kubernetes node's containerd is separate from the host Docker image store. Load the image:

```bash
docker save voting/auth-service:dev | docker exec -i <k8s-node-container> ctr -n k8s.io images import -
```

See `docs/kubernetes-deployment.md` for the full procedure.

## Cleanup

### Remove stopped containers and dangling images

```bash
docker container prune -f
docker image prune -f
```

### Remove everything, including volumes

```bash
# DESTROYS DATA — use with care
docker compose down -v
docker system prune -a --volumes
```

**Do not run `docker system prune -a --volumes` if you have other Docker projects on this machine.** It removes all unused data, not just this project's.

### Free disk space

```bash
docker system df    # see what's using space
```

If Images is large (multiple GB), older `voting/*` image versions may be lingering. Find them with:

```bash
docker images | findstr voting
```

Remove old images by ID.

## Dockerfile checklist for adding a new module

If you add a new service (e.g., `vote-audit-service`):

1. Add it to the parent `pom.xml` under `<modules>`.
2. Create `vote-audit-service/Dockerfile` — copy from an existing service and change four items:
    - `-pl vote-audit-service` (in two places).
    - `COPY vote-audit-service/src/`.
    - `COPY --from=build /workspace/vote-audit-service/target/*.jar app.jar`.
    - The `EXPOSE` port.
3. Add `COPY vote-audit-service/pom.xml vote-audit-service/pom.xml` to every existing Dockerfile. Missing this breaks every other service's build.
4. Add it to `docker-compose.yml` — service block with `build:`, `image:`, `environment:`, `depends_on:`, and `healthcheck:`.
5. Add `.env` variables — `<SERVICE>_PORT` and `<SERVICE>_DB_URL` if stateful.
6. Add the port to `README.md` and `docs/environment-configuration.md`.

**The most-forgotten step is #3.** If you forget it, the next `docker compose build` fails on every service with `"Child module does not exist."`

## What this guide does NOT cover

- **Kubernetes deployment:** See `docs/kubernetes-deployment.md` (planned).
- **Production image hardening:** Distroless base, SBOM, and signed images are out of scope for this project.
- **Registry and CI/CD:** There is no CI pipeline; images are built locally.
- **Compose profiles:** The Compose file does not use profiles; all 14 services start on `up -d`.

## Summary

| Task | Command | Time |
|---|---|---|
| Start infrastructure only | `docker compose up -d postgres redis kafka` | ~30 seconds |
| Start everything | `docker compose up -d` | 4–6 minutes (first run) |
| Build one service | `docker compose build <svc>` | 5–8 minutes cold, 1–2 minutes warm |
| Rebuild and restart one | `docker compose build <svc> && docker compose up -d <svc>` | 2–9 minutes |
| Check health | `docker compose ps` | Instant |
| Check a service's environment | `docker exec votingapp-<svc> env` | Instant |
| See logs | `docker compose logs -f <svc>` | — |
| Stop and keep data | `docker compose down` | ~5 seconds |
| Stop and wipe data | `docker compose down -v` | ~5 seconds |

The most common mistake is forgetting that `.env` is read only by Docker Compose — **not by IntelliJ**. When running from IntelliJ, every environment variable must be set explicitly in the run configuration.

---

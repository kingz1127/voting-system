# Local Development Guide

**Last updated:** Batch 11.2

Step-by-step guide to getting the system running on a Windows
development machine. This document assumes you're starting from a clean
checkout and have never run the system before.

If you're on Linux or macOS, most commands are the same --- substitute
`./` for `\` in paths and use `openssl` instead of PowerShell's random
generation.

## Prerequisites

  -----------------------------------------------------------------------
Tool                    Version                 Verify
  ----------------------- ----------------------- -----------------------
**JDK**                 17 (must match parent   `java -version`
POM's `<release>`)

**Maven**               3.9+                    `mvn -version`

**Docker Desktop**      Latest, with WSL2       `docker version`
backend

**Docker memory**       ≥ 8 GiB                 Docker Desktop →
Settings → Resources →
Memory

**Git**                 Any recent              `git --version`
-----------------------------------------------------------------------

**Do not use JDK 21+.** The parent POM targets Java 17. Newer JDKs may
compile but cause subtle runtime issues. If `mvn -version` reports a
different JDK than `java -version`, Maven uses its own --- check both.

**Stop local PostgreSQL and Redis if they're running.** They will
conflict with Docker ports 5432 and 6379.

``` cmd
:: If PostgreSQL is installed as a Windows service
net stop postgresql-x64-18
Verify no conflict:

```cmd
netstat -ano | findstr ":5432 :6379 :9092"
Should return nothing. If it returns PIDs, something is holding the port — investigate before proceeding.
```

## \## Step 1 --- Clone and configure

git clone `<repo-url>`{=html} nigerian-voting-system cd
nigerian-voting-system`\backend`{=tex} Create `.env` from the template:

``` cmd
copy .env.example .env
```

Open `.env` in an editor. You need to set (or confirm):

# PostgreSQL

POSTGRES_USER=postgres
POSTGRES_PASSWORD=`<change-this-for-anything-but-local>`{=html}

# JWT --- must be at least 32 bytes

JWT_SIGNING_KEY=`<generate-with-openssl-rand-base64-32>`{=html}

# Vote encryption --- must be byte-identical across ballot and tally

BALLOT_AES_KEY=`<generate-with-openssl-rand-base64-32>`{=html}
TALLY_AES_KEY=`<same-value-as-BALLOT_AES_KEY>`{=html}

# Email (optional for first run)

BREVO_SMTP_USERNAME= BREVO_SMTP_PASSWORD= To generate a key on Windows:

``` powershell
[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))
```

Or if you have OpenSSL on `PATH`:

``` cmd
openssl rand -base64 32
```

If you skip the AES key, the ballot-service will generate an ephemeral
key at startup and log a warning. Tally-service will refuse to start
(fail-closed). The warning looks like:

\*\*\* JWT SECRET NOT CONFIGURED --- USING EPHEMERAL RANDOM KEY \*\*\*
For local testing that's fine --- but every restart invalidates all
previous votes. For consistent behaviour, always set the key.

## Step 2 --- Start infrastructure

From `backend/`:

``` cmd
docker compose up -d postgres redis kafka
```

Wait for all three to be healthy:

``` cmd
docker compose ps
```

Expected:

``` text
votingapp-postgres   Up ... (healthy)
votingapp-redis      Up ... (healthy)
votingapp-kafka      Up ... (healthy)
```

Kafka takes 30--60 seconds to be ready. If it shows (health: starting)
for more than 90 seconds:

docker compose logs kafka --tail 60 Common issues:

No security protocol defined for listener CONTROLLER --- the .env is
missing CONTROLLER:PLAINTEXT in KAFKA_LISTENER_SECURITY_PROTOCOL_MAP.

Unable to bind to port --- another Kafka is running on 9092. Check with
netstat -ano \| findstr :9092.

## Step 3 --- Run the full stack (Docker-only path)

If you don't need IntelliJ debugging:

``` cmd
docker compose up -d
```

Wait \~3--5 minutes for all 14 containers to be healthy:

``` cmd
docker compose ps
```

Verify each service:

``` cmd
curl http://localhost:8082/actuator/health
curl http://localhost:8083/actuator/health
:: ... through 8091
```

All should return {"status":"UP",...}.

Proceed to Step 5 (Super Admin onboarding).

## Step 4 --- Run a single service in IntelliJ (development path)

If you want to debug a specific service with breakpoints:

### 4a. Stop the Docker version of that service

docker compose stop auth-service Only stop the service you'll run in
IntelliJ. Leave the other 13 containers running.

### 4b. Open the module in IntelliJ

File → Open → `backend/pom.xml`. IntelliJ imports the whole reactor.

### 4c. Configure the run configuration

Run → Edit Configurations → + → Spring Boot:

Name: AuthService (local)

Main class: com.votingapp.auth.AuthServiceApplication

Use classpath of module: auth-service

Modify options → Add VM options: -Dspring.profiles.active=dev

Modify options → Add environment variables:

``` text
SPRING_PROFILES_ACTIVE=dev;JWT_SIGNING_KEY=<from-.env>;KAFKA_BOOTSTRAP_SERVERS=localhost:9092;REDIS_HOST=localhost;REDIS_PORT=6379
```

For `ballot-service`, add BALLOT_AES_KEY=\<from-.env\>. For
tally-service, add TALLY_AES_KEY=\<from-.env\>.

Use semicolons, not spaces or newlines when entering multiple env vars
in IntelliJ's field. If you paste with newlines, IntelliJ may interpret
them as a single value.

4d. Run and verify Click the green Run button. Expected startup log ends
with:

``` text
The following 1 profile is active: "dev"
Tomcat started on port 8083 (http) with context path '/'
Started AuthServiceApplication in X.XXX seconds
```

If you see No active profile set, falling back to "default", the
SPRING_PROFILES_ACTIVE=dev env var isn't being read. Check the Run
Configuration's Environment variables field.

If you see \*\*\* JWT SECRET NOT CONFIGURED --- USING EPHEMERAL RANDOM
KEY \*\*\*, JWT_SIGNING_KEY isn't set.

If you see UnknownHostException: kafka or Connection refused:
localhost:9092, KAFKA_BOOTSTRAP_SERVERS=localhost:9092 isn't set (the
default is kafka:9092, which only resolves inside Docker).

## Step 5 --- Super Admin onboarding

The `auth-service` seeds a Super Admin account on first startup. Check
the logs:

``` cmd
docker compose logs auth-service | findstr "SUPER ADMIN"
```

If run from IntelliJ, watch the IntelliJ console for:

``` text
*** SUPER ADMIN CREATED ***
*** Username: superadmin ***
*** Password: <random-12-char> ***
*** Change this password immediately after login! ***
```

Copy the password. It is printed once.

Log in:

``` cmd
curl -X POST http://localhost:8080/auth/login ^
  -H "Content-Type: application/json" ^
  -d "{\"username\":\"superadmin\",\"password\":\"<paste-password>\"}"
Expected response:

```json
{
  "accessToken": "eyJ...",
  "refreshToken": "...",
  "expiresIn": 900
}
Copy the accessToken. Test an admin-only endpoint:

```cmd
curl http://localhost:8080/audit ^
  -H "Authorization: Bearer <accessToken>"
```

Should return an empty page ({"content":\[\],...}).

If you lose the password Delete the Super Admin row and restart
`auth-service`:

``` cmd
docker exec votingapp-postgres psql -U postgres -d auth ^
  -c "DELETE FROM user_account WHERE role = 'SUPER_ADMIN';"
docker compose restart auth-service
```

The seeder runs again and prints a new password.

## Step 6 --- Aggregated Swagger UI

Once the gateway and at least one service are running with the `dev`
profile:

``` text
http://localhost:8080/webjars/swagger-ui/index.html
```

Note the path --- /webjars/swagger-ui/index.html, not
/swagger-ui/index.html. Springdoc serves the UI from the webjar
location. Both paths may work depending on version; if one 404s, try the
other.

The dropdown lists all 10 backend services. For a service's docs to
load:

The service must be running on its configured port.

The service must have SPRING_PROFILES_ACTIVE=dev set.

Its auth filter must permit /v3/api-docs and /swagger-ui/\*\*.

If a service shows "Unauthorized", its filter is blocking the Swagger
path --- see the troubleshooting guide.

## Step 7 --- Run tests

Tests use Testcontainers, which spins up real Postgres and Kafka
containers. This requires Docker to be running with ≥ 8 GiB memory.

From `backend/`:

``` cmd
mvn test
The full reactor takes 20–40 minutes. To run one module:

```cmd
mvn -pl auth-service test
```

Do not run mvn test from two terminals in parallel. Testcontainers will
exceed Docker's memory limit and containers will fail to start.

If a test fails with Container startup failed:

Check docker ps -a \| findstr testcontainers --- leftover containers
from a previous run.

docker container prune -f to clean up.

Retry.

## Common first-run failures

"Port 5432 is already allocated" A local PostgreSQL is running:

``` cmd
net stop postgresql-x64-18
```

Or find the process:

``` cmd
netstat -ano | findstr :5432
tasklist /FI "PID eq <pid>"
"Port 8085 is already allocated"
ScpTrayApp.exe (smart card software) is squatting on 8085. Either:

Stop the tray app.

Remap candidate-service: in docker-compose.yml, change - "${CANDIDATE_PORT}:${CANDIDATE_PORT}" to - "18085:${CANDIDATE_PORT}".

"The IDENTITY_SERVER_PORT variable is not set"
The `.env` on disk is stale. Check:

```cmd
findstr /N "IDENTITY_PORT" .env
```

Should print IDENTITY_PORT=8082 (with the \_PORT suffix, not
\_SERVER_PORT). Fix the .env.

"no configuration file provided: not found" You're running docker
compose from the wrong directory. It must be run from backend/ (where
docker-compose.yml lives).

"failed to read .env: unexpected character ; in variable name" The
`.env` has a line starting with `;` (a semicolon). Docker's .env parser
only accepts \# for comments. Open the file and remove the ; line.

"no port specified: :`<empty>`{=html}" The compose file references a
\${VARIABLE} that isn't set in .env. Check the variable names --- common
mistake: .env has IDENTITY_SERVER_PORT but compose expects
IDENTITY_PORT.

Build OOM: "cannot allocate memory" You tried to build 4+ services in
parallel. Build one at a time:

``` cmd
docker compose build auth-service
docker compose build election-service
:: etc.
```

Or increase Docker Desktop memory (Settings → Resources → Memory → 8+
GiB).

Kafka: "No security protocol defined for listener CONTROLLER" In `.env`,
`KAFKA_LISTENER_SECURITY_PROTOCOL_MAP` must include
CONTROLLER:PLAINTEXT:

KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT,CONTROLLER:PLAINTEXT


    Restart Kafka: docker compose up -d kafka.

    "ghost container" — "No such container: <id>"
    A previous docker compose down didn't clean up. Fix:

    ```cmd
    docker compose down
    :: Restart Docker Desktop (tray icon → Restart)
    docker compose up -d
    Or: docker compose down --remove-orphans && docker compose up -d

## Workflow summary

  --------------------------------------------------------------------------------------------------------
I want to...                        Command
  ----------------------------------- --------------------------------------------------------------------
Start infra only                    `docker compose up -d postgres redis kafka`

Start full stack                    `docker compose up -d`

Stop full stack, keep data          `docker compose down`

Stop full stack, wipe data          `docker compose down -v`

Rebuild one service                 `docker compose build <service> && docker compose up -d <service>`

Run one service in IntelliJ         `docker compose stop <service>` then run from IntelliJ

Run all tests                       `mvn test` from `backend/`

Run one module's tests              `mvn -pl <module> test`

See service logs                    `docker compose logs -f <service>`

Access a database                   `docker exec -it votingapp-postgres psql -U postgres -d <db>`
--------------------------------------------------------------------------------------------------------

## What to do after first run

Change the Super Admin password (the seeded password is printed in
logs).

Create a test election via the gateway API (see docs/api-reference.md,
planned).

Register a test voter via identity-service → voter-service.

Cast a test vote via ballot-service.

Watch the tally update in live-results-service.

For a full end-to-end walkthrough, see docs/api-reference.md (planned
for Batch 11.3).

## What NOT to do in development

Do not commit .env. It contains real credentials for local use. The
.gitignore excludes it --- verify.

Do not expose the Docker stack to the internet. Ports 8082--8091 are
published to localhost but would be reachable from the LAN if the
firewall allows.

Do not use docker compose down -v casually. It wipes Postgres, Redis,
and Kafka volumes. Only use when you want a clean slate.

Do not run the full test suite on a machine with \< 8 GiB Docker memory.
Testcontainers will fail with OOM.

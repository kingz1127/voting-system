# Troubleshooting

**Last updated:** Batch 11.3

Every failure mode encountered during the project's development and deployment, with the exact error message and the fix. Organized by phase. Search this file for the error text you're seeing — it may save you an hour.

**If your error isn't here**, run the diagnostic commands at the bottom first.

## Build phase — Maven

### `Child module /workspace/<module> of /workspace/pom.xml does not exist`

**Cause:** The parent POM declares all 12 modules, but the Dockerfile only copied two of the 12 POM files. Maven reads `<modules>` in `pom.xml` and fails if any declared module's POM is missing on disk.

**Fix:** Add all 12 module POM files to every relevant Dockerfile. The build stage needs:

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
COPY notification-service/pom.xml  notification-service/pom.xml
COPY audit-service/pom.xml          audit-service/pom.xml
```

If you add a new module to `pom.xml`, add its POM to every Dockerfile that builds the multi-module project. Missing module POMs can break service builds.

### `/bin/sh: 1: mvn: not found`

**Cause:** The base image is `eclipse-temurin:17-jdk-jammy` (JDK only) instead of a Maven image.

**Fix:** Use a Maven image in the Dockerfile's build stage:

```dockerfile
# WRONG
FROM eclipse-temurin:17-jdk-jammy AS build

# RIGHT
FROM maven:3.9-eclipse-temurin-17 AS build
```

### `No goals have been specified for this build`

This occurs during a Docker build, rather than a local Maven build.

**Cause:** The Dockerfile has no proper runtime entrypoint. The container inherits the Maven base image's default entrypoint, which is `mvn`. Running Maven without arguments produces this error.

**Fix:** Add the runtime stage and entrypoint to the Dockerfile:

```dockerfile
# ---- runtime stage ----
FROM eclipse-temurin:17-jre-jammy
RUN groupadd -r app && useradd -r -g app app
WORKDIR /app
COPY --from=build /workspace/<service>/target/*.jar app.jar
USER app
EXPOSE <port>
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

Replace `<service>` and `<port>` with the actual service directory and port.

Not sure which services have it? In Windows Command Prompt:

```cmd
findstr /N "FROM ENTRYPOINT" *\Dockerfile
```

Check that each relevant Dockerfile has a build stage, a runtime stage, and the correct runtime entrypoint.

### `Premature end of Content-Length delimited message body`

**Cause:** The connection to Maven Central dropped during a download. This is usually a network issue rather than a project bug.

**Fix:** Retry the build. Docker's layer cache may preserve completed steps, but it cannot necessarily resume a partially downloaded artifact.

If it keeps failing:

- Remove `dependency:go-offline` from the Dockerfile if it is downloading unnecessary plugins and dependencies. `mvn package` will resolve the dependencies required by the build.
- Add Maven Resolver HTTP retries:

```bash
MAVEN_OPTS="-Daether.connector.http.retryHandler.count=10" mvn package
```

The command above is a Unix-style example. On Windows, configure `MAVEN_OPTS` in the appropriate shell or use the equivalent environment-variable syntax.

### `failed to resolve reference "docker.io/bitnami/kafka:3.7": not found`

**Cause:** The referenced Bitnami Kafka image tag is no longer available from the configured registry.

**Fix:** Switch to a verified, available Kafka image, such as Apache Kafka's official image:

```yaml
kafka:
  image: apache/kafka:3.9.0
```

The example is the version used in this troubleshooting record; verify image availability and compatibility before adopting it.

The environment variables may differ between Kafka images. Apache Kafka's official image uses a different configuration convention from Bitnami's `KAFKA_CFG_*` variables. See `docs/docker-guide.md` for the environment-variable mapping used by this project.

### `cannot allocate memory` / process killed during parallel build

**Cause:** Docker Desktop's memory limit is too low for parallel Maven builds. Four JVMs using approximately 800 MB each can require around 3.2 GB before accounting for other containers and operating-system overhead. Docker Desktop's default allocation may be insufficient.

**Fix:**

Build one service at a time:

```cmd
docker compose build <single-service>
```

Or increase Docker Desktop's memory allocation:

**Settings → Resources → Memory → 8+ GiB**

Avoid building four or more services in parallel on a machine with less than 8 GiB allocated to Docker.

## Startup phase — Docker Compose

### `failed to read .env: unexpected character ";" in variable name`

**Cause:** The `.env` file contains a line beginning with `;`. Docker Compose uses `#` for comments, not a leading semicolon.

**Fix:** Open `.env`, find the line beginning with `;`, and change it to `#` or remove it. If it is a duplicate setting, such as a commented-out `SPRING_PROFILES_ACTIVE=docker` followed by `SPRING_PROFILES_ACTIVE=dev`, remove the obsolete line.

Verify in Windows Command Prompt:

```cmd
findstr /N ";" .env
```

Review any matches. Semicolons can be legitimate inside quoted values, so do not delete them indiscriminately.

### `The "<VAR>" variable is not set. Defaulting to a blank string`

**Cause:** The Compose file references a variable such as `${VOTER_PORT}`, but `.env` has a different name, such as `VOTER_SERVER_PORT`, or the variable is missing.

**Fix:** Compare the variable names in `.env` and `docker-compose.yml`:

```cmd
findstr /N "VOTER_PORT" .env docker-compose.yml
```

Both files should use the intended name, such as `VOTER_PORT`. Correct whichever reference is wrong.

The `application.yml` configuration must also use the intended variable names. Mismatches can cause a service to fall back to its default value, which may not match the Compose port mapping or healthcheck.

### `no port specified: :<empty>`

**Cause:** A variable referenced in `docker-compose.yml` is empty because `.env` has a different variable name or the variable is missing.

**Fix:** Follow the previous steps to compare `.env`, `docker-compose.yml`, and `application.yml`.

### `Error response from daemon: Bind for 0.0.0.0:<port> failed: port is already allocated`

**Cause:** Another process on the host is listening on the requested port. Common examples include:

- `8080` — IIS, other Docker containers, or development servers.
- `8085` — `ScpTrayApp.exe`, a smart-card tray application.
- `5432` — a local PostgreSQL installation.
- `6379` — local Redis.
- `9092` — another Kafka instance.

**Fix:** Find the process ID (PID):

```cmd
netstat -ano | findstr :<port>
```

Identify the process:

```cmd
tasklist /FI "PID eq <pid>"
```

Either stop the conflicting process if it is safe to do so, or remap the host port in `docker-compose.yml`:

```yaml
ports:
  - "18080:8080"
```

Here, host port `18080` maps to container port `8080`. The application inside the container continues to listen on `8080`.

### `dependency failed to start: container votingapp-kafka is unhealthy`

**Cause:** Kafka failed its healthcheck. Two common possibilities:

**Possibility 1: Controller listener security protocol is missing.**

The `.env` file may not include `CONTROLLER:PLAINTEXT` in `KAFKA_LISTENER_SECURITY_PROTOCOL_MAP`.

**Fix:**

```dotenv
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT,CONTROLLER:PLAINTEXT
```

Then restart Kafka:

```cmd
docker compose up -d kafka
```

Use this mapping only if it matches the listener names in your actual Kafka configuration.

**Possibility 2: Healthcheck is too strict.**

The `kafka-topics.sh` command starts a JVM on each probe and may time out under load.

The current healthcheck in this troubleshooting record uses a Bash TCP check instead:

```bash
bash -c '</dev/tcp/localhost/9092'
```

If the healthcheck was changed back to `kafka-topics.sh`, consider reverting it. A TCP check only proves that a connection can be opened; it does not prove that Kafka is fully ready to serve requests.

### `dependency failed to start: container votingapp-tally is unhealthy`

**Cause:** `VoteDecryptionServiceImpl` refuses to start because `TALLY_AES_KEY` is unset.

**Fix:** Check `.env`:

```cmd
findstr TALLY_AES_KEY .env
```

The key must be set and, according to this project's current configuration, must equal `BALLOT_AES_KEY`.

```dotenv
BALLOT_AES_KEY=<32-byte-base64>
TALLY_AES_KEY=<same-value>
```

Use a securely generated key in the format expected by the application. Do not commit real keys to source control.

Restart the tally service:

```cmd
docker compose up -d tally-service
```

### `database "identity" does not exist`

**Cause:** The PostgreSQL initialization script `01-create-databases.sql` did not run. This can happen when the `pgdata` volume already exists from an earlier startup because PostgreSQL only runs initialization scripts when initializing an empty data directory.

**Fix:** First inspect the database container and its logs. If the volume contains data you need, do not delete it. Back up the databases and determine whether the missing database can be created safely.

**Warning:** `docker compose down -v` removes Compose-managed named volumes and can delete data for PostgreSQL and other stateful services. It is destructive.

For a disposable development environment where data loss is acceptable, the full reset procedure is:

```cmd
docker compose down -v
docker compose up -d postgres redis kafka
```

Wait for PostgreSQL to become healthy, then inspect its databases:

```cmd
docker exec votingapp-postgres psql -U postgres -c "\l"
```

Verify that the nine expected databases exist, then start the remaining services:

```cmd
docker compose up -d
```

Verify whether the initialization script ran:

```cmd
docker compose logs postgres | findstr "running /docker-entrypoint-initdb.d"
```

Look for a message showing that `/docker-entrypoint-initdb.d/01-create-databases.sql` was executed. Exact log wording may differ by PostgreSQL image version.

### `Error response from daemon: No such container: <long-hex-id>`

**Cause:** Docker Compose has a stale reference to a container that no longer exists. This may happen after running `down -v` and `up -d` in rapid succession or after a Docker Desktop crash.

**Fix:**

```cmd
docker compose down
```

Restart Docker Desktop using the tray icon, then:

```cmd
docker compose up -d
```

Alternatively:

```cmd
docker compose down --remove-orphans
docker compose up -d
```

The `--remove-orphans` flag removes containers associated with the Compose project that are not defined in the current configuration. Review the project and container names before using it.

### Container is `(healthy)` but `curl localhost:<port>` returns `HTTP/0.9` or `Empty reply from server`

**Cause:** A non-Docker process may be occupying the host port. The container can be healthy while host-side requests reach a different process.

For example, `ScpTrayApp.exe` may intercept port `8085`, while IIS or another development server may occupy `8080`.

**Fix:** Test the service from inside its container:

```cmd
docker exec votingapp-<service> wget -qO- http://localhost:<port>/actuator/health
```

If it returns a healthy response such as `{"status":"UP"}`, the application may be healthy inside the container while the host-side port mapping is incorrect or conflicting.

Then either:

- Stop the conflicting host process after identifying it with `netstat` and `tasklist`.
- Remap the host port, for example `"18085:8085"` in `docker-compose.yml`.
- Use container-local health checks for development diagnostics.

Replace `<service>` and `<port>` with the actual values.

## Runtime — Spring Boot

### `No active profile set, falling back to 1 default profile: "default"`

**Cause:** The service started without `SPRING_PROFILES_ACTIVE=dev` in its environment. Docker may get this from `.env`; an IntelliJ run configuration must set it explicitly.

**Fix:**

In Docker, check `.env`:

```cmd
findstr SPRING_PROFILES_ACTIVE .env
```

The value should match the intended profile, such as `SPRING_PROFILES_ACTIVE=dev` or `SPRING_PROFILES_ACTIVE=docker`.

In IntelliJ:

**Run → Edit Configurations → Environment variables**

Set:

```text
SPRING_PROFILES_ACTIVE=dev
```

**Impact of the wrong profile:**

- `default` or `docker`: Swagger may be disabled, and `/v3/api-docs` may return 404.
- `dev`: Swagger may be enabled and DEBUG logging may be configured for `com.votingapp`.

The exact behavior depends on the project's active `application.yml` configuration.

### `*** JWT SECRET NOT CONFIGURED — USING EPHEMERAL RANDOM KEY ***`

**Cause:** `JWT_SIGNING_KEY` is empty, so the auth service generates a random key at startup.

**Impact:** Tokens issued before a restart may become invalid after the key changes. In a multi-service setup, tokens issued by the auth service may not validate at the gateway if each service uses a different signing key.

**Fix:**

In Docker, check `.env`:

```cmd
findstr JWT_SIGNING_KEY .env
```

Set `JWT_SIGNING_KEY` to a securely generated key in the format expected by the application. The project's configuration expects a Base64 value representing at least 32 bytes of secret material.

In IntelliJ, add `JWT_SIGNING_KEY=<value>` to the run configuration's environment variables.

Never commit the actual secret to Git or include it in shared logs.

In the gateway, this error is fatal:

```text
java.lang.IllegalStateException: app.jwt.secret (JWT_SIGNING_KEY) is required at the gateway.
```

This is intentional: a gateway without the required signing or validation key configuration cannot reliably validate the tokens issued by the auth service.

### `app.crypto.aes-key (TALLY_AES_KEY) is required`

**Cause:** `TALLY_AES_KEY` is empty. `VoteDecryptionServiceImpl` refuses to start without it (fail-closed behavior).

**Fix:** Set `TALLY_AES_KEY` in `.env` for Docker or in IntelliJ's environment variables. According to this project's current configuration, it must equal `BALLOT_AES_KEY`.

**Why fail-closed?** If the tally service starts without the required key, it cannot reliably decrypt the encrypted vote payloads. Failing at startup is safer than accepting an invalid configuration.

### `UnknownHostException: No such host is known (kafka)` or `(redis)` or `(postgres)`

**Cause:** The service is running on the host through IntelliJ, but its `application.yml` still resolves a Docker-only service name such as `kafka:9092`. Those names normally resolve only within the Docker Compose network.

**Fix:** When running from IntelliJ on the host, set:

```dotenv
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
REDIS_HOST=localhost
```

The datasource URL defaults to `localhost:5432` in the configuration described by this project, so no PostgreSQL override is needed if the port is mapped and no other database is occupying it.

Verify the infrastructure containers:

```cmd
docker compose ps
```

Check the host ports:

```cmd
netstat -ano | findstr ":9092 :6379 :5432"
```

Use the actual Kafka host port configured in Compose.

### `Connection refused: localhost:9092` (from IntelliJ)

**Cause:** Kafka is not running, or the expected host port is not mapped.

**Fix:**

Check Kafka health:

```cmd
docker compose ps
```

Check whether the host port is listening:

```cmd
netstat -ano | findstr :9092
```

If both look correct but the client still cannot connect, inspect `KAFKA_ADVERTISED_LISTENERS`.

For example:

```dotenv
KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://kafka:9092,PLAINTEXT_HOST://localhost:29092
```

With this example configuration, the host listener is `localhost:29092`, while containers on the Compose network use `kafka:9092`.

If IntelliJ is running on the host and Kafka advertises `localhost:29092` for host clients, use:

```dotenv
KAFKA_BOOTSTRAP_SERVERS=localhost:29092
```

The bootstrap address must match the actual host listener and port mapping.

### `Swagger UI 404 on /v3/api-docs`

**Cause:** One of the following:

- `SPRING_PROFILES_ACTIVE` is not `dev`, and springdoc is disabled in the default profile.
- `springdoc.api-docs.enabled: false` is set in the active profile.
- The request is reaching the wrong service or path.

If the authentication filter is blocking the request, the response is more likely to be 401 than 404.

**Fix:** Check the startup log. It should show the expected active profile, for example:

```text
The following 1 profile is active: "dev"
```

Then run:

```cmd
curl -i http://localhost:<port>/v3/api-docs
```

Interpret the response:

- `200` — springdoc is responding.
- `404` — check the path, service, active profile, and springdoc configuration.
- `401` — investigate authentication-filter behavior as described below.

### `401 Unauthorized on /v3/api-docs`

**Cause:** A custom authentication filter, such as `JwtAuthenticationFilter`, `GatewayHeaderAuthFilter`, or `JwtAuthenticationGatewayFilter`, runs before the Spring Security `permitAll()` rule and rejects requests without credentials.

**Fix:** If Swagger paths are intentionally public in the development profile, add an early return in the relevant filter's `doFilterInternal` method before authentication is enforced:

```java
String path = request.getRequestURI();

if (path.startsWith("/v3/api-docs")
        || path.startsWith("/swagger-ui")
        || path.startsWith("/webjars")
        || path.startsWith("/actuator")) {
    filterChain.doFilter(request, response);
    return;
}
```

Adapt this example to the filter's actual request and response types. Do not make sensitive Actuator endpoints publicly accessible in a real deployment. Restrict this exception to the intended paths and environment.

Also check the gateway's `PublicPaths` class:

```java
public static boolean isPublic(String path) {
    return path.startsWith("/v3/api-docs")
        || path.startsWith("/swagger-ui")
        || path.startsWith("/webjars")
        || path.endsWith("/v3/api-docs"); // proxied paths
}
```

The `endsWith("/v3/api-docs")` condition allows paths such as `/identity-service/v3/api-docs` to be recognized. Verify that it does not unintentionally expose unrelated endpoints.

### `Whitelabel Error Page` / 404 on the gateway

**Cause:** Spring Cloud Gateway does not automatically provide a custom error view for every error. A 404 or 500 may display a Whitelabel error page.

**Fix:** Inspect the actual gateway logs:

```cmd
docker compose logs api-gateway --tail 60
```

Look for the route that failed. A common cause is a route URI pointing to a service that is not running or is unreachable.

## Runtime — Flyway / Database

### `Flyway upgrade recommended: PostgreSQL 18.4 is newer than this version of Flyway`

**Cause:** A local PostgreSQL 18.4 instance may be running instead of the project's Docker PostgreSQL 16 instance. The connection URL in `application.yml` uses `localhost:5432`, which may resolve to the local instance.

**Impact:** Flyway may still work, but the warning indicates a version mismatch. Migrations tested against PostgreSQL 16 may behave differently against PostgreSQL 18.

**Fix:** If you intend to use the Docker database, stop the local PostgreSQL service in an elevated Windows Command Prompt:

```cmd
net stop postgresql-x64-18
```

The service name may differ on your machine. Confirm it before stopping it.

Alternatively, keep the local PostgreSQL instance but make sure you understand that its data is separate from the Docker stack's data.

### `Migration V1__init.sql failed` or `Schema "public" is up to date`

`Schema "public" is up to date` is not an error. It means the migration has already been applied and no new migration is pending.

If the migration failed, the log should show the specific SQL error and often the relevant line.

Common causes include:

- A table being created twice.
- A missing `IF NOT EXISTS` where it is appropriate.
- A foreign key referencing a table in another database. PostgreSQL does not support ordinary cross-database foreign keys.

**Fix:** Read the specific SQL error in the logs and correct the migration strategy.

Do not modify an already-applied versioned migration such as `V1__init.sql`. Flyway detects checksum changes and may reject the migration. Add a new migration, such as `V<N+1>__description.sql`, to change the schema safely.

### `Unable to obtain connection from Flyway`

**Cause:** The database URL is wrong, the database is unavailable, or the database does not exist. This may be the same underlying problem as `database "identity" does not exist`.

**Fix:** Verify the datasource URL, database name, credentials, network reachability, and PostgreSQL container health. Follow the steps under the missing-database entry if appropriate.

## Runtime — Kafka

### `Consumer failed to start` / `Timeout waiting for Kafka broker`

**Cause:** Kafka is unreachable from the service. The problem may be an incorrect `KAFKA_BOOTSTRAP_SERVERS` value or a Kafka container that is down.

**Fix:** Check Kafka's health:

```cmd
docker compose ps | findstr kafka
```

Check whether the broker accepts connections from inside its container:

```cmd
docker exec votingapp-kafka bash -c '</dev/tcp/localhost/9092' && echo OK
```

Check connectivity from a service container:

```cmd
docker exec votingapp-tally bash -c '</dev/tcp/kafka/9092' && echo OK
```

If the second check fails, the service may be on the wrong network or the bootstrap address may be incorrect.

These commands require Bash. Confirm that the image includes it.

### `Connection to node -1 (localhost/127.0.0.1:9092) could not be established`

**Cause:** A client inside a container is resolving `localhost` to that same container rather than to the Kafka container. This usually happens when `KAFKA_BOOTSTRAP_SERVERS=localhost:9092` is configured inside Docker.

**Fix:** Inside Docker, use the Kafka service name:

```dotenv
KAFKA_BOOTSTRAP_SERVERS=kafka:9092
```

On the host through IntelliJ, use the mapped host listener, for example:

```dotenv
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
```

Check the actual environment inside the tally container:

```cmd
docker exec votingapp-tally env | findstr KAFKA_BOOTSTRAP
```

The container value should match the Docker network configuration.

## Runtime — Redis

### `Unable to connect to Redis`

**Cause:** Similar to the Kafka connection error. `REDIS_HOST` may be set to `localhost` inside a container, or Redis may be unavailable.

**Fix:**

- Inside Docker: `REDIS_HOST=redis`
- On the host through IntelliJ: `REDIS_HOST=localhost`

Check the auth container's environment:

```cmd
docker exec votingapp-auth env | findstr REDIS_HOST
```

Verify that Redis is healthy using `docker compose ps` and check the mapped port if the client is running on the host.

## Runtime — Gateway

### `503 Service Unavailable` from the gateway

**Cause:** The gateway routed to a downstream service that returned 503, or the route target is unreachable.

**Fix:** Check the downstream service directly:

```cmd
curl http://localhost:<port>/actuator/health
```

If the service is healthy but the gateway still returns 503, inspect gateway logs:

```cmd
docker compose logs api-gateway --tail 60
```

Confirm the route URI, service name, network, and target port.

### `404 Not Found` from the gateway for a known endpoint

**Cause:** The gateway route does not match the requested path, or the downstream endpoint does not exist at the path being forwarded.

For example, the route predicate may be incorrect, or the downstream service may expose a different path than expected.

**Fix:** Inspect the gateway routes in the resolved Compose configuration:

```cmd
docker compose config | findstr "Path="
```

Confirm that the route path matches the request path and that the downstream endpoint exists:

```cmd
curl http://localhost:<downstream-port>/<endpoint>
```

Replace the placeholders with the actual port and endpoint.

## Runtime — IntelliJ

### `ClassNotFoundException: com.votingapp.gateway.GatewayApplication`

**Cause:** The class was not compiled, or `target/classes` is empty or stale.

**Fix:** In IntelliJ, select **Build → Rebuild Project**.

Alternatively, build the module and its required dependencies:

```cmd
mvn -pl <module> -am package
```

Then run the application again using the correct module and run configuration.

### `Port 8083 was already in use`

**Cause:** Another service or Docker container is already bound to port `8083`.

**Fix:** If the service is running in Docker:

```cmd
docker compose stop auth-service
```

If a stray Java process is listening on the port:

```cmd
netstat -ano | findstr :8083
tasklist /FI "PID eq <pid>"
```

If it is safe to terminate the identified process:

```cmd
taskkill /PID <pid> /F
```

Verify the PID before killing the process.

### Environment variables in IntelliJ aren't reaching the service

**Cause:** Environment variables were pasted into the **Program arguments** field instead of the **Environment variables** field.

**Symptom:** Startup fails with an error similar to:

```text
Location 'file:./config/*/application-dev JWT_SIGNING_KEY=... .yaml' must end with '*/'
```

Spring Boot is treating the pasted environment-variable text as part of a configuration-file path.

**Fix:** In IntelliJ, open:

**Run → Edit Configurations**

Then:

- Ensure **Program arguments** is empty unless the application genuinely requires arguments.
- Select **Modify options → Add environment variables**.
- Paste the `KEY=value` pairs into the environment-variable field.

For example:

```text
SPRING_PROFILES_ACTIVE=dev;JWT_SIGNING_KEY=<value>
```

The exact separator may vary by IntelliJ version and platform. Use the environment-variable editor to add individual entries if necessary.

Verify that the run-configuration preview shows the values under **Environment variables**, not **Program arguments**.

### No tests were executed when running a test class

**Cause:** The test class name does not match Maven Surefire's test-discovery conventions.

Common default patterns include:

- `*Test.java`
- `Test*.java`
- `*Tests.java`
- `*TestCase.java`

**Fix:** Rename the test class to follow the project's naming convention, such as `EligibilityCheckServiceTest.java`, and rerun the test.

If the class already matches a supported pattern, inspect the Maven Surefire configuration and the command used to run the test.

### `Testcontainers: Container startup failed` / `Out of memory`

**Cause:** Docker Desktop does not have enough memory for parallel Testcontainers runs. Each Kafka container may require approximately 1 GB or more depending on configuration.

**Fix:**

- Increase Docker Desktop memory allocation to 8+ GiB if the host has sufficient RAM.
- Avoid running `mvn test` simultaneously from multiple terminals.
- Clean up only confirmed disposable containers that were left behind by failed test runs.
- Retry the failing module alone.

The following command removes all stopped containers, not just Testcontainers created by this project, so review the consequences before using it:

```cmd
docker container prune -f
```

### `No qualifying bean of type 'org.springframework.kafka.core.KafkaTemplate'`

**Cause:** Spring Boot may auto-configure a `KafkaTemplate` with generic types that do not match a specifically typed injection point. For example, injecting `KafkaTemplate<String, Object>` may fail if the available bean's declared generic type differs.

**Fix:** One possible approach is to inject a wildcard-typed template:

```java
private final KafkaTemplate<?, ?> kafkaTemplate;
```

However, the generic types must still match the method calls you make. Depending on the application, the cleaner solution may be to configure an appropriately typed `KafkaTemplate<String, Object>` bean explicitly or inject the correctly qualified bean.

Do not add unchecked casts or use raw types in production code without understanding the type-safety consequences. Tests should use the same intended configuration wherever possible.

### `NoSuchMethodError` / `NoClassDefFoundError` after adding a dependency

**Cause:** A version conflict between a transitive dependency and a direct dependency.

**Fix:** Inspect the dependency tree:

```cmd
mvn -pl <module> dependency:tree | findstr <conflicting-artifact>
```

Identify the conflicting versions. If appropriate, exclude the transitive dependency in the relevant `pom.xml`:

```xml
<exclusions>
    <exclusion>
        <groupId>com.foo</groupId>
        <artifactId>conflicting-artifact</artifactId>
    </exclusion>
</exclusions>
```

Alternatively, pin the intended compatible version in the parent POM's dependency management section. Confirm compatibility across the modules before forcing a version.

## Diagnostic commands

When you don't know where to start, run these checks in order.

### Is the stack up?

```cmd
docker compose ps
```

Expect approximately 14 containers in the documented stack, with the expected services healthy. If fewer are running, identify the first missing or unhealthy dependency.

The exact count depends on the Compose configuration and whether optional services are enabled.

### Is a service reachable from the host?

```cmd
curl -i http://localhost:<port>/actuator/health
```

If it fails, check whether the port is mapped. `docker compose ps` should show the expected host-to-container port mapping.

### What is the service actually doing?

```cmd
docker compose logs <service> --tail 100
```

Look for `Started <Service>Application` or an exception explaining why startup failed.

### What environment variables does the container see?

```cmd
docker exec votingapp-<service> env | findstr "<VARIABLE_NAME>"
```

Compare the result with the intended configuration in `.env`.

**Security warning:** Environment output may expose secrets. Only inspect it locally, and never paste unredacted output into a public issue or shared report.

### What's listening on a port?

```cmd
netstat -ano | findstr :<port>
tasklist /FI "PID eq <pid>"
```

Use the PID to identify the process occupying the port.

### Are Docker images present?

```cmd
docker images | findstr voting
```

The documented setup expects approximately 11 application images. The actual number depends on the image naming convention and whether common modules are packaged separately.

### Is the Kafka broker reachable?

```cmd
docker exec votingapp-kafka bash -c '</dev/tcp/localhost/9092' && echo "Kafka OK"
```

This checks TCP connectivity from inside the Kafka container. It does not validate every broker operation.

### Is a service reachable from another service?

```cmd
docker exec votingapp-tally bash -c '</dev/tcp/auth-service/8083' && echo "auth OK"
```

Confirm that `auth-service` is the correct DNS name and `8083` is the actual listening port. A TCP connection test alone does not confirm that the authentication API is functioning correctly.

### Are Kafka topics present?

```cmd
docker exec votingapp-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

Check that the required topics exist, including `vote.cast`.

### Does the PostgreSQL database have the expected tables?

```cmd
docker exec votingapp-postgres psql -U postgres -d auth -c "\dt"
```

Change `auth` to the relevant database name when checking another service.

### What does the audit log show?

```cmd
curl "http://localhost:8080/audit" -H "Authorization: Bearer <token>"
```

Use a valid token with the required permissions. Protect the response because audit entries may contain sensitive information.

## When all else fails

Follow this sequence for a local development environment where restarting services is safe:

1. Stop the stack:

   ```cmd
   docker compose down
   ```

2. Restart Docker Desktop using the tray icon.

3. Wait for Docker Desktop to settle, typically 30–60 seconds.

4. Start the infrastructure services:

   ```cmd
   docker compose up -d postgres redis kafka
   ```

5. Wait until the infrastructure containers report healthy:

   ```cmd
   docker compose ps
   ```

6. Start the remaining services:

   ```cmd
   docker compose up -d
   ```

7. Watch the stack for approximately three minutes:

   ```cmd
   docker compose ps
   ```

8. If a service is still failing, inspect its logs:

   ```cmd
   docker compose logs <failing-service> --tail 200
   ```

   Search this file for the exact error message.

**Do not blindly restart or tear down a live election environment.** During a consequential voting period, preserve logs and evidence first, assess the effect on submitted votes, and follow the incident-response procedure in `docs/incident-response.md`.

If the error isn't in this file, gather the following information:

- The exact error text.
- The affected service.
- The output of `docker compose ps`.
- The output of `docker compose logs <service> --tail 60`, with secrets and personal data redacted.
- Whether the service worked previously, including changes since the last working commit:

  ```cmd
  git log --oneline -10
  ```

Then search for the exact error along with the relevant technology, such as `"Spring Boot <error text>"`, `"Docker <error text>"`, or `"Kafka <error text>"`.

Often, another developer has encountered the same issue. Start with the exact error message, verify the version and environment, and test any suggested fix before applying it to the project.

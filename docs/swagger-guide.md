# Swagger / OpenAPI Guide

**Last updated:** Batch 11.3

How Swagger is configured, how to access it, how to authorize against protected endpoints, and what to do when it doesn't work. This is the troubleshooting companion to the interactive documentation at `http://localhost:8080/webjars/swagger-ui/index.html`.

## Overview

Each REST service exposes its own OpenAPI specification at `/v3/api-docs` and its own Swagger UI at `/swagger-ui/index.html`. The gateway aggregates the service specifications into a single page with a dropdown.

**Swagger is only enabled in the `dev` profile.** In the default or `docker` profile, `springdoc.api-docs.enabled: false`; the endpoints return `404`.

This is deliberate: the OpenAPI specification enumerates endpoints, parameters, and error codes. Exposing it in production may disclose internal implementation details.

## Accessing Swagger

### Aggregated UI — all services

`http://localhost:8080/webjars/swagger-ui/index.html`

**Note the path:** `/webjars/swagger-ui/index.html`, not `/swagger-ui/index.html`. Springdoc serves the UI from the WebJar location. Both paths may work depending on the version and configuration; if one returns `404`, try the other.

The dropdown at the top of the page lists the configured services. Selecting one loads that service's API documentation in the same page.

**For a service's documentation to load in the dropdown:**

1. The service must be running on its configured port.
2. The service must have `SPRING_PROFILES_ACTIVE=dev` active.
3. The service's authentication filter must permit `/v3/api-docs` and `/swagger-ui/**` without authentication.
4. The gateway's `PublicPaths` must permit `/v3/api-docs` and the proxied paths, such as those ending in `/v3/api-docs`.

If any condition is missing, the dropdown may show `Unauthorized` or `Failed to fetch` for that service. Other services may continue to work.

### Per-service UI

Each service also exposes its own Swagger UI when running with the `dev` profile.

| Service | URL |
|---|---|
| Identity | `http://localhost:8082/swagger-ui/index.html` |
| Auth | `http://localhost:8083/swagger-ui/index.html` |
| Election | `http://localhost:8084/swagger-ui/index.html` |
| Candidate | `http://localhost:8085/swagger-ui/index.html` |
| Voter | `http://localhost:8086/swagger-ui/index.html` |
| Ballot | `http://localhost:8087/swagger-ui/index.html` |
| Tally | `http://localhost:8088/swagger-ui/index.html` |
| Live results | No REST Swagger UI — WebSocket-focused service |
| Notification | `http://localhost:8090/swagger-ui/index.html` |
| Audit | `http://localhost:8091/swagger-ui/index.html` |

The per-service UI is useful when the aggregated UI fails for one service and you want to determine whether the problem is in the gateway or the service itself.

### Per-service OpenAPI JSON

The raw specification, consumed by API tooling, is available at:

`http://localhost:<port>/v3/api-docs`

Example:

```bash
curl http://localhost:8083/v3/api-docs | jq .
```

The response is a large JSON object beginning with fields such as `"openapi"`, `"info"`, and `"paths"`.

---

## Authorizing in Swagger UI

Swagger UI can call protected endpoints if you provide a valid JWT.

### Step 1 — Get a token

Using `curl` and `jq`:

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"superadmin","password":"<seeded-password>"}' \
  | jq -r .accessToken)

echo "$TOKEN"
```

Or request the response manually:

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"superadmin","password":"<seeded-password>"}'
```

Copy the `accessToken` value from the response.

Replace `<seeded-password>` with your locally configured development credential. Do not commit credentials or expose tokens in screenshots, logs, or issue trackers.

### Step 2 — Paste the token into Swagger UI

1. Open the aggregated or per-service Swagger UI.
2. Click **Authorize** at the top right.
3. In the authorization dialog, paste the access token **without** the `Bearer ` prefix if the configured security scheme adds that prefix automatically.
4. Click **Authorize**, then **Close**.

Swagger UI should now include `Authorization: Bearer <token>` in requests to protected endpoints covered by the configured bearer scheme.

### Step 3 — Test a protected endpoint

Try `GET /audit`, which is restricted to `SUPER_ADMIN`.

1. Expand the Audit section.
2. Select `GET /audit`.
3. Click **Try it out**.
4. Click **Execute**.

Expected results:

- `200` — the request is authorized and audit entries are returned.
- `401` — the token is missing, invalid, or expired.
- `403` — authentication succeeded, but the account lacks the required role or permission.

### Token expiry

JWT access tokens expire after 15 minutes (`access-token-ttl: PT15M`).

When a token expires, Swagger UI may return `401` for protected requests. Obtain a new token and authorize again.

Swagger UI does not automatically refresh the token unless a refresh flow has been explicitly implemented in its configuration. For long test sessions, re-authenticate as needed.

---

## How aggregation works

The gateway's `application.yml`, under the `dev` profile, contains a configuration similar to:

```yaml
springdoc:
  swagger-ui:
    urls:
      - name: identity-service
        url: /identity-service/v3/api-docs
      - name: auth-service
        url: /auth-service/v3/api-docs
      # ... eight more entries
```

Each entry becomes an item in the Swagger UI dropdown. The configured URL is a gateway path that routes to the service's `/v3/api-docs` endpoint.

The gateway has corresponding routes, for example:

```yaml
- id: identity-service-docs
  uri: ${IDENTITY_SERVICE_URL:http://localhost:8082}
  predicates:
    - Path=/identity-service/v3/api-docs
  filters:
    - RewritePath=/identity-service/v3/api-docs, /v3/api-docs
```

When Swagger UI requests `/identity-service/v3/api-docs`:

1. The gateway matches the `identity-service-docs` route.
2. `RewritePath` strips the prefix and forwards the request as `/v3/api-docs`.
3. identity-service serves its OpenAPI JSON.
4. The gateway returns the response to Swagger UI.

The gateway's `PublicPaths.isPublic()` must permit `/identity-service/v3/api-docs`, or the request may be rejected with `401` before routing.

The implementation described by this guide includes:

```java
if (path.endsWith("/v3/api-docs")) {
    return true;
}
```

This matches the proxied documentation paths without listing each service individually. Verify that the actual gateway implementation contains this rule and that it is restricted to the intended development configuration.

---

## Troubleshooting

### 404 on `/v3/api-docs` for a service

**Cause:** Springdoc is disabled for the active profile.

**Fix:** Check the first few lines of the service's startup log. It should indicate:

```text
The following 1 profile is active: "dev"
```

If it says `default` or `docker`:

- **Docker:** Set `SPRING_PROFILES_ACTIVE=dev` in `.env` for local development, then recreate or restart the relevant containers as appropriate.
- **IntelliJ:** Add `SPRING_PROFILES_ACTIVE=dev` to the run configuration's environment variables.

If the active profile is `dev` but `/v3/api-docs` still returns `404`, check `application.yml`:

```yaml
springdoc:
  api-docs:
    enabled: true
```

Ensure this configuration is under the `dev` profile and confirm that `springdoc-openapi-starter-webmvc-ui` is included in the service's `pom.xml`.

### 401 on `/v3/api-docs` for a service

**Cause:** The service's custom authentication filter may be blocking the request before Spring Security's `permitAll()` rule takes effect.

**Fix:** In the filter's `doFilterInternal` method, add an early pass-through for the intended public development documentation paths:

```java
String path = request.getRequestURI();

if (path.startsWith("/v3/api-docs")
        || path.startsWith("/swagger-ui")
        || path.startsWith("/webjars")) {
    filterChain.doFilter(request, response);
    return;
}
```

Only add `/actuator` to this exception if the relevant actuator endpoints are intentionally public in that environment. Do not inadvertently expose sensitive actuator endpoints.

**Filters to inspect:**

- auth-service: `JwtAuthenticationFilter`
- audit-service: `GatewayHeaderAuthFilter`
- election-service, candidate-service, voter-service, ballot-service, tally-service, live-results-service: each has a filter in its `security/` package
- api-gateway: `JwtAuthenticationGatewayFilter`

Search for filter implementations:

```bash
grep -r "doFilterInternal" backend/*/src/main/java/com/votingapp/*/security/
```

Every applicable filter needs to handle documentation paths correctly. If you fix one service and the dropdown still shows `Unauthorized` for another, inspect that service's filter too.

### 401 on `/identity-service/v3/api-docs` through the gateway

**Cause:** The gateway's `JwtAuthenticationGatewayFilter` is blocking the request because `PublicPaths.isPublic()` does not match the proxied documentation URL.

**Fix:** Check:

`api-gateway/src/main/java/com/votingapp/gateway/security/PublicPaths.java`

The `isPublic` method should include a rule equivalent to:

```java
if (path.endsWith("/v3/api-docs")) {
    return true;
}
```

This matches proxied paths such as `/identity-service/v3/api-docs` and `/audit-service/v3/api-docs`.

Keep this exception scoped to the development environment. The gateway should not accidentally expose development documentation routes in production.

### Swagger UI loads but the dropdown is empty

**Cause:** The `urls:` list is missing from `application.yml` or is nested under the wrong profile or configuration section.

**Fix:** Verify that `springdoc.swagger-ui.urls` is under the `dev` profile in:

`api-gateway/src/main/resources/application.yml`

Example:

```yaml
---
spring:
  config:
    activate:
      on-profile: dev

springdoc:
  swagger-ui:
    enabled: true
    path: /swagger-ui.html
    urls:
      - name: identity-service
        url: /identity-service/v3/api-docs
      - name: auth-service
        url: /auth-service/v3/api-docs
      # ... eight more entries
```

YAML indentation matters. `springdoc:` must be at the root level, not nested under `spring:`.

### Swagger UI shows `Failed to fetch` for a specific service

**Cause:** The gateway cannot reach the downstream service, the service is not running, or its OpenAPI endpoint is unavailable.

**Fix:** Check the service's health endpoint:

```bash
curl -i http://localhost:<port>/actuator/health
```

If the service is healthy, inspect the gateway route target:

```powershell
docker compose config | Select-String "identity-service"
```

The URI must point to the correct host and port:

- **Docker-to-Docker:** Usually `http://identity-service:8082`, using the Compose service name.
- **Gateway running directly on the host:** Usually `http://localhost:8082`.

Use the address appropriate to where the gateway process is running. `localhost` inside a container refers to that container, not another service or the host machine.

### `Failed to load API definition. Fetch error: Unauthorized`

**Cause:** The service's `/v3/api-docs` endpoint returns `401`. One of the filter or gateway authorization issues described above is likely responsible.

Test both paths:

```bash
# Direct to service: tests the service's filter
curl -i http://localhost:8091/v3/api-docs

# Through gateway: tests the gateway and service path
curl -i http://localhost:8080/audit-service/v3/api-docs
```

Interpret the results:

- **Direct `401`:** The service's filter or security configuration is blocking the request.
- **Direct `200`, gateway `401`:** The gateway's `PublicPaths` or gateway security configuration is blocking it.
- **Both `200`:** The endpoints are responding successfully; refresh Swagger UI and check the browser's network panel if the issue persists.

### 500 Internal Server Error on `/v3/api-docs`

**Cause:** Springdoc failed while generating the OpenAPI specification. One possible cause is a `@RestControllerAdvice` class or exception handler that springdoc cannot introspect correctly.

**Fix:** Inspect the service logs first to identify the actual exception. If the problem is related to an exception-handler class being included in schema discovery, try excluding it from the generated documentation.

For example:

```java
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Hidden
@RestControllerAdvice
public class GlobalExceptionHandler {
    // Exception handlers
}
```

If the exception is associated with a particular handler method, investigate whether that method's annotations or return types are causing the problem. Adding `@Hidden` to the class and, where appropriate, individual handler methods may help, but it is not a universal fix.

**Alternative:** Restrict springdoc to the controller package:

```yaml
springdoc:
  packages-to-scan: com.votingapp.<service>.controller
```

Replace `<service>` with the actual package name. Confirm the package path is correct for that service.

### Whitelabel Error Page on `/swagger-ui.html`

**Cause:** The requested path may not match the configured Swagger UI path.

Try these alternatives:

- `/swagger-ui.html`
- `/swagger-ui/index.html`
- `/webjars/swagger-ui/index.html`

Different springdoc versions and `swagger-ui.path` settings can map the UI differently.

For this project, the expected paths are:

- **Gateway:** `http://localhost:8080/webjars/swagger-ui/index.html`
- **Individual services:** `http://localhost:<port>/swagger-ui/index.html`

If none work, verify the active profile and the service's springdoc configuration.

### Swagger UI uses the wrong token after re-login

**Cause:** Swagger UI may retain the previous authorization value in the browser session or local storage.

**Fix:**

1. Click **Authorize**.
2. Click **Logout** for the existing authorization.
3. Paste the new access token.
4. Click **Authorize**, then **Close**.

Alternatively, clear the browser's site data for localhost and reload the UI. This also clears other site-specific state, so use it only when appropriate.

### `Try it out` doesn't show a response body

**Cause:** A cross-origin request may be blocked by the browser, or the gateway may be returning an error before the request reaches the downstream service.

**Fix:**

- Use the aggregated UI at port `8080`, with requests routed through the gateway.
- Use the per-service UI on the same port as the service being tested.
- Avoid configuring the aggregated UI to call a downstream port directly unless CORS is intentionally configured for that origin.

If the aggregated UI at port `8080` still shows CORS errors, inspect the browser console and network panel. Then check the gateway logs:

```bash
docker compose logs api-gateway --tail 60
```

Do not assume every missing response body is caused by CORS; inspect the HTTP status and response headers as well.

---

## Exporting the OpenAPI specification

Use the generated specifications for client generation, linting, API testing, and tooling.

### Export one service

```bash
curl http://localhost:8083/v3/api-docs \
  -o auth-service-openapi.json
```

The JSON contains the service's OpenAPI specification. It can be imported into Postman or Insomnia, or used with OpenAPI Generator.

### Export all REST services

Run the following in Bash from the project root, with the services running under the `dev` profile:

```bash
mkdir -p openapi

for svc in identity:8082 auth:8083 election:8084 candidate:8085 voter:8086 ballot:8087 tally:8088 notification:8090 audit:8091; do
    name="${svc%%:*}"
    port="${svc##*:}"
    curl --fail --silent --show-error \
      "http://localhost:$port/v3/api-docs" \
      -o "openapi/$name.json" || exit 1
done
```

This exports the nine listed REST services. The live-results service is omitted because its main interface is WebSocket-based rather than a conventional REST API. If it exposes documented REST endpoints, include it when appropriate.

The export command stops on the first failed request rather than silently leaving an incomplete collection.

### Generate a Java client

Example:

```bash
openapi-generator-cli generate \
  -i openapi/auth.json \
  -g java \
  -o generated-clients/auth-client
```

This requires `openapi-generator-cli` to be installed. It is not part of this project by default.

---

## Disabling Swagger

Disable Swagger when preparing a deployment for an audience that should not access development documentation.

### Per service

The default profile is expected to contain:

```yaml
springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false
```

Run with `SPRING_PROFILES_ACTIVE=docker`, or leave the profile unset if the default profile has the intended disabled configuration. Then verify:

```bash
curl -i http://localhost:8083/v3/api-docs
```

Expected result: `404 Not Found`.

### Gateway

The gateway's `springdoc.swagger-ui.enabled` setting should be enabled only under the `dev` profile. Set `SPRING_PROFILES_ACTIVE=docker` and restart or recreate the gateway as appropriate.

### What "disabled" means

When Swagger is disabled:

- `/v3/api-docs` should return `404` because springdoc does not register the endpoint.
- Swagger UI should be unavailable.
- Actuator endpoints remain governed by their own configuration and security rules.
- Business endpoints should continue to work normally.

Swagger is optional tooling. Disabling it should not disable the application's business functionality.

**Important:** hiding Swagger is not a substitute for authentication, authorization, network isolation, or production security configuration.

---

## Adding a new endpoint to Swagger

Springdoc generates the OpenAPI specification from controller annotations. Adding a standard endpoint generally requires no separate OpenAPI file.

Example:

```java
@GetMapping("/users/{id}")
public UserResponse getUser(@PathVariable UUID id) {
    return userService.findById(id);
}
```

For richer documentation, add `@Operation` and `@ApiResponse`:

```java
@Operation(
    summary = "Get user by ID",
    description = "Returns 404 if the user is not found"
)
@ApiResponse(responseCode = "200", description = "User found")
@ApiResponse(responseCode = "404", description = "User not found")
@GetMapping("/users/{id}")
public UserResponse getUser(@PathVariable UUID id) {
    return userService.findById(id);
}
```

For schemas to render correctly:

- DTOs should have accessible properties and suitable getters or record components.
- `@Schema(description = "...")` on DTO fields or components adds field-level descriptions.
- `@Parameter` on method parameters adds parameter descriptions.
- Return types and exception responses should accurately represent the endpoint's actual behavior.

After adding an endpoint, open `/v3/api-docs` or Swagger UI to verify the generated operation, schema, and response codes.

---

## What this guide does NOT cover

- **Writing OpenAPI specifications by hand:** This project uses springdoc generation rather than hand-written YAML specifications.
- **OAuth2/OIDC flows in Swagger UI:** The project uses JWT bearer authentication, not OAuth2.
- **Custom Swagger themes or branding:** The default springdoc UI is used.
- **Swagger Hub or external publishing:** The specification is intended for local development.

---

## Summary

| Task | URL or command |
|---|---|
| Aggregated Swagger UI | `http://localhost:8080/webjars/swagger-ui/index.html` |
| Per-service Swagger UI | `http://localhost:<port>/swagger-ui/index.html` |
| Per-service OpenAPI JSON | `http://localhost:<port>/v3/api-docs` |
| Authorize in UI | Click **Authorize** and paste the JWT without `Bearer ` if the UI adds it |
| Get a token | `POST /auth/login` with local superadmin credentials |
| Debug a service-level docs `401` | `curl -i http://localhost:<port>/v3/api-docs` |
| Debug a gateway docs `401` | `curl -i http://localhost:8080/<service>-service/v3/api-docs` |
| Investigate docs `500` | Inspect service logs; check controller and exception-handler introspection |
| Disable Swagger | Set `SPRING_PROFILES_ACTIVE=docker` and restart, after verifying the profile configuration |

Swagger is a development convenience, not a production feature. If it stops working, verify the active profile first: a service running without `dev` is a common cause of unavailable documentation.

**Project scope reminder:** this is a personal, non-official election-system simulation for learning and portfolio demonstration. It is not an INEC system and should not be used to conduct official Nigerian elections.
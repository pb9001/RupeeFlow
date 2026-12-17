# Phase 10.4 — Spring Boot Backend Deployment on Render

Status: **SPA/security fix complete; owner approval required before commit or deployment**.

## Phase 10.4/10.5 SPA security fix

### Root cause

The homepage returned HTTP 401 because `SecurityConfig` ended its authorization
rules with `anyRequest().authenticated()`. That rule applied to `/` and React
client routes before `SpaForwardController` could forward them to `index.html`.

### Fix

- Kept the explicit public authentication and health endpoints unchanged.
- Kept `/api/admin/**`, protected account endpoints, and all remaining `/api/**`
  endpoints authenticated/role-restricted.
- Permitted the non-API frontend resource/navigation space after the API rules,
  including `/`, `index.html`, and React deep links.
- Kept SPA forwarding limited to extensionless routes excluding the `api`
  segment.
- Added a missing-asset guard so dotted paths return 404 instead of the React
  shell. Unknown `/api/**` requests therefore remain API security responses and
  never return `index.html`.
- Preserved JWT, CSRF, CORS, secure refresh-cookie, session, and role behavior.

### Regression verification

`BackendQaTests` now verifies public `/`, public `/dashboard`, missing asset 404,
protected `/api/users/me` 401, and unknown API endpoint 401. Frontend lint and
production build pass. Backend execution is currently blocked in this workspace:
the Maven wrapper fails with `Cannot start maven from wrapper` and no system
`mvn` executable is installed. No database was accessed.

The previously observed cloud MySQL startup timeout remains an unresolved
production reliability issue. Database timeout settings were not changed.

Local Maven regression follow-up: the HTTP 500 was caused by the absent test-time
`static/index.html`, not by authentication. Added a small test-only shell fixture;
the production Dockerfile still supplies the real React build. BackendQaTests now
passes 34/34, including missing assets returning 404 and protected/unknown APIs
remaining outside the SPA fallback. The complete offline Maven suite was run with
Temurin Java 21 and H2 only; no production database was accessed.

## Render startup reliability investigation

The deployed configuration already uses Render's dynamic `PORT`; Tomcat defaults
to all interfaces, now made explicit with `server.address=0.0.0.0`. Confirmed
configuration issues were the Hikari idle-time warning (`idleTimeout` defaulted
to 600 seconds while `maxLifetime` was 540 seconds), absent bounded MySQL socket
timeouts, and a one-millisecond Hikari initialization-fail timeout that did not
provide a useful startup retry window. These are now corrected with explicit
bounded connect/socket timeouts, a 30-second bounded initialization retry window,
and idle timeout below max lifetime. The 15-second socket timeout remains the
default because the observed successful handshake completed in about 8.9 seconds;
it is configurable through `DB_SOCKET_TIMEOUT_MS` if Enzonic supplies evidence that
cold-start handshakes need longer. A 60-second default would unnecessarily delay
failure and conflicts with the 30-second bounded Hikari startup retry window.

The 8.9-second successful MySQL connection is confirmed evidence that the
database handshake can complete; it does not prove why Render's later port scan
timed out. The remaining likely causes are startup timing under the 512 MB/0.1
CPU allocation or an intermittent handshake delay. `/api/health` now verifies a
live database connection and returns 503 until database readiness, so health is
not falsely reported. No database records or timeout settings in the database
were changed. Render logs covering the exact port-scan window are still required
to establish whether Tomcat completed startup, restarted, or was OOM-killed. The
unsupported hard 128 MB metaspace cap was removed; heap sizing remains bounded by
the 55% MaxRAMPercentage setting without imposing an unmeasured metaspace ceiling.
Targeted health tests now cover sanitized HTTP 200 and HTTP 503 responses.

No Render service was created or changed. No database was accessed, no backend was
started, and no commit or push was performed. Budget remains ₹0.

## Static resource serving fix

The production bundle failure was caused by `SpaForwardController`'s nested
extensionless catch-all mapping also matching `/assets/...`. Valid bundles were
therefore intercepted before Spring MVC's static-resource handler; missing assets
were converted to JSON errors by the global exception handler. The SPA mappings
now exclude the `assets` path, and `NoResourceFoundException` is mapped to a
sanitized HTTP 404. Deep-link routes continue to forward to `index.html`, while
CSS and JavaScript resources use Spring's normal MIME-aware resource handling.

Regression coverage uses actual CSS and JavaScript test resources and verifies
HTTP 200 plus `text/css`/`text/javascript` content types, missing assets return
404, deep links remain public, and protected/unknown API routes remain protected.
The React production build completed successfully; the executable Spring Boot
JAR was packaged locally and all 2 asset references in its `index.html` were
present under `BOOT-INF/classes/static/assets/`. No generated frontend build
artifacts are tracked.

## Unified same-origin architecture

Added the repository-root `Dockerfile` for one Render Free Docker Web Service. Its
three stages install frontend dependencies with `npm ci`, build React with
`VITE_API_BASE_URL=/api`, copy `frontend/dist` into Spring Boot's
`src/main/resources/static`, and package one executable Java 21 JAR. Spring serves
the React shell and `/api/**` from the same HTTPS origin. The existing
`backend/Dockerfile` remains available for an independent backend-only workflow.

`SpaForwardController` forwards `/`, extensionless client routes, and nested
extensionless client routes to `index.html`. Its route pattern excludes the `api`
first segment; dotted files remain Spring static resources. API endpoints,
`/api/health`, and static assets are therefore not intercepted by the SPA fallback.

## Production review

| Area | Result |
|---|---|
| Runtime | Java 21 JRE Alpine, non-root `rupeeflow` user |
| Memory | `MaxRAMPercentage=65`, `InitialRAMPercentage=20`, Serial GC, exit on OOM; suitable for 512 MB Free instance |
| Port | `server.port=${PORT:8080}` and Docker health check use Render `PORT` |
| Health | Public `GET /api/health`; Docker `HEALTHCHECK` polls it after a 45-second start period; this is a process/HTTP health check, not a database readiness query |
| Profile | Docker defaults to `SPRING_PROFILES_ACTIVE=prod` |
| Shutdown | Spring graceful shutdown with a 20-second phase timeout |
| HTTP limits | Tomcat max 20 threads, 2 spare, 20 accept queue, 100 connections |
| Database | Enzonic host/database are environment-driven; JDBC uses `sslMode=VERIFY_IDENTITY`, `requireSSL=true`, UTC, and routed `DB_USERNAME` |
| Schema safety | `spring.jpa.hibernate.ddl-auto=validate`; no create/update/drop behavior |
| Pool | Hikari max 4/minimum idle 1, short connection/validation timeouts |
| Scheduler | Disabled by default with `SCHEDULER_ENABLED=false`; sleeping Free services make in-process cron unreliable |
| JWT | Mandatory `JWT_SECRET`; access/refresh lifetimes environment-configurable |
| Refresh cookies | HttpOnly, Secure, SameSite=Strict, scoped to browser auth path |
| CORS | One explicit `TRUSTED_FRONTEND_ORIGIN`; credentials enabled; no wildcard origin |
| CSRF | Browser cookie mutations require the non-simple `X-RupeeFlow-Session: 1` header; requests without it remain protected by Spring Security CSRF matching |
| HTTPS | Render edge HTTPS plus forwarded-header handling and HSTS response header |
| Unified origin | PASS — React `/api` calls, refresh cookies, CORS origin, and REST API share the Render Web Service origin |

## Required backend Render environment

Set these in the Render dashboard, never in Git:

```text
SPRING_PROFILES_ACTIVE=prod
DB_HOST=rupeeflow-ktbhyv.db.enzonic.com
DB_PORT=3306
DB_NAME=main
DB_USERNAME=u_cq79sjhbzo.rupeeflow-ktbhyv
DB_PASSWORD=<enter securely in Render; never paste into chat or Git>
JWT_SECRET=<at least 32 random bytes; enter securely>
TRUSTED_FRONTEND_ORIGIN=https://<exact-frontend-host>
SCHEDULER_ENABLED=false
```

Optional defaults are already safe: `DB_POOL_MAX_SIZE=4`,
`DB_POOL_MIN_IDLE=1`, `DB_CONNECTION_TIMEOUT_MS=10000`,
`JWT_ACCESS_EXPIRATION_MINUTES=15`, `JWT_REFRESH_EXPIRATION_DAYS=30`, and
`PASSWORD_RESET_EXPIRATION_MINUTES=30`.

## Render dashboard configuration

Backend Web Service:

```text
Plan: Free
Region: United States
Root directory: backend
Runtime: Docker
Dockerfile: backend/Dockerfile (when repository root is used) or Dockerfile (when root is backend)
Health check path: /api/health
Auto-deploy: owner choice after approval
```

The Dockerfile is written for either a Render service rooted at `backend` (the
recommended setting, where its Dockerfile is simply `Dockerfile`) or a repository
root configuration that explicitly points to `backend/Dockerfile`. Do not configure
a paid instance, card verification, or paid database.

## Unified Render dashboard configuration

Create one Web Service with:

```text
Plan: Free
Region: United States
Root directory: repository root
Runtime: Docker
Dockerfile: Dockerfile
Health check path: /api/health
```

The exact unified HTTPS URL is the service's `https://<service>.onrender.com`
origin. Set `TRUSTED_FRONTEND_ORIGIN` to that exact origin. No separate Render
Static Site is needed for the unified architecture, and `VITE_API_BASE_URL=/api`
is baked into the image at build time.

## Exact intended deployment file list

These are the files in scope for the Phase 10.2/10.3 production deployment
checkpoint. The unrelated pre-existing root artifact `r`, build output,
dependencies, credentials, and temporary caches are excluded:

```text
backend/Dockerfile
Dockerfile
backend/src/main/resources/application-prod.properties
backend/src/main/java/com/rupeeflow/backend/config/SecurityConfig.java
backend/src/main/java/com/rupeeflow/backend/controller/HealthController.java
backend/src/main/java/com/rupeeflow/backend/controller/SpaForwardController.java
frontend/public/_redirects
frontend/.env.production.example
rupeeflow_cloud_schema.sql
PHASE_10_2_PROGRESS.md
PHASE_10_3_PROGRESS.md
PHASE_10_4_PROGRESS.md
```

`backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java` contains the
scale-only assertion correction validated in Phase 10.2 and should be included if
the owner's commit includes that completed test fix. Do not include `.env` files,
`target/`, `dist/`, `node_modules/`, the root `r`, passwords, or generated Maven
caches.

## Owner actions before deployment

1. Approve the exact file list and choose the same-origin or separate-service
   frontend arrangement.
2. Enter the backend environment values in Render; use the verified routed JDBC
   username above and enter secrets only in Render's secret fields.
3. If using separate services, set the frontend build variable to the exact
   backend HTTPS `/api` URL before building.
4. Review the generated diff, then make the deployment commit and push only after
   explicit owner approval. Deploying is outside this review and has not begun.
5. After deployment, check `/api/health`, Render logs, CORS preflight, browser
   login, refresh rotation, logout, and a deep-linked frontend route.

## Validation

- Static production review: PASS — profile, Docker runtime, dynamic port, memory,
  pool, graceful shutdown, schema validation, TLS, and security settings reviewed.
- Frontend/backend source workflows remain independent: `frontend/npm run dev`
  and `backend/mvnw spring-boot:run` are unchanged.
- Frontend validation: PASS — `npm run lint` and `npm run build`.
- Backend validation: PASS — default H2 suite, 41 tests, 0 failures, 0 errors,
  0 skipped; no normal local or cloud database was accessed.
- SPA/security source review: PASS — fallback excludes the `api` segment and dotted
  assets; existing auth, CORS, CSRF, cookie and HTTPS configuration is unchanged.
- Docker image validation: BLOCKED — Docker is not installed in this workspace.
  Render must perform the repository-root multistage Docker build.

## Closure state

Phase 10.4 unified deployment preparation is complete. Deployment itself is
intentionally blocked pending owner approval. Phase 10.4 must not be marked
deployed until the owner performs the approved Render actions.

## Commit and push result

- Sensitive-data scan: PASS — no credentials, private keys, password values, JWT
  secrets, private environment files, caches, build artifacts, or `r` staged.
- `git diff --check`: PASS.
- Deployment commit: `fb5e21a1e6689d8c50f29b13e463671ddd7fb95b`.
- Commit message: `Prepare RupeeFlow for unified production deployment on Render`.
- Push: PASS — pushed to `origin/main` without force.
- Remote verification: PASS — `origin/main` matches the local commit hash.
- Docker build remains unverified because Docker is unavailable locally; Render
  must execute the repository-root Docker build after owner deployment approval.

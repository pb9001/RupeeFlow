# Phase 10.2 — Production Configuration and Security

Status: closed locally; deployment and cloud database work intentionally not performed.

## Changes

- Added `backend/src/main/resources/application-prod.properties` for Java 21/Render.
  It uses Render's `PORT`, requires environment-provided database credentials and JWT
  secret, targets Enzonic MySQL database `main`, requires TLS with
  `sslMode=VERIFY_IDENTITY`, bounds Hikari to four connections by default, and keeps
  scheduled jobs disabled by default for sleeping-service safety.
- Added a two-stage `backend/Dockerfile` with a non-root Java 21 runtime, bounded JVM
  memory settings suitable for Render Free's 512 MB limit, dynamic port support, and
  an `/api/health` Docker health check.
- Production security retains bearer JWT access tokens, rotated HttpOnly/Secure/
  SameSite=Strict refresh cookies, explicit configured CORS, CSRF protection for
  cookie-backed browser mutations via the required non-simple session header, and
  forwarded HTTPS/HSTS handling. The hard-coded localhost health CORS annotation was
  removed so the configured origin is authoritative.
- Added `frontend/.env.production.example` with the preferred same-origin `/api`
  base URL and `frontend/public/_redirects` for Render SPA fallback routing.
- Added `rupeeflow_cloud_schema.sql`: 18 tables, 24 foreign-key relationships,
  indexes/constraints, and 16 anonymous default categories. It targets existing
  database `main` and contains no database creation, drops, users, credentials, or
  local financial data.

## Required Render environment variables

Backend service:

```text
SPRING_PROFILES_ACTIVE=prod
DB_HOST=rupeeflow-ktbhyv.db.enzonic.com
DB_PORT=3306
DB_NAME=main
DB_USERNAME=<Enzonic username>
DB_PASSWORD=<Enzonic password>
JWT_SECRET=<at least 32 random bytes>
TRUSTED_FRONTEND_ORIGIN=https://<your-render-frontend>.onrender.com
SCHEDULER_ENABLED=false
```

Optional: `JWT_ACCESS_EXPIRATION_MINUTES`, `JWT_REFRESH_EXPIRATION_DAYS`,
`PASSWORD_RESET_EXPIRATION_MINUTES`, `DB_POOL_MAX_SIZE` and
`DB_CONNECTION_TIMEOUT_MS`. Never commit their values.

Frontend service:

```text
VITE_API_BASE_URL=/api
```

This requires a same-origin reverse-proxy arrangement. If Render uses separate
static-site and web-service URLs without a proxy, set `VITE_API_BASE_URL` to the
backend's HTTPS `/api` URL and set `TRUSTED_FRONTEND_ORIGIN` to the static site's
exact HTTPS origin.

## Deployment instructions (not executed)

1. Create the free Render backend Web Service with root directory `backend`, Docker
   runtime, United States region, and the environment values above.
2. Create the free Render Static Site with root directory `frontend`, build command
   `npm ci && npm run build`, publish directory `dist`, and `VITE_API_BASE_URL=/api`.
3. Before first startup, run `rupeeflow_cloud_schema.sql` against the already-created
   Enzonic `main` database using the provider's TLS-capable SQL client. Do not run it
   against local `rupeeflow` or `rupeeflow_test`.
4. Verify the backend `/api/health`, frontend SPA deep links, browser login/refresh,
   and Render logs. No deployment or cloud connection was made in Phase 10.2.

## Validation

- `npm run lint`: PASS.
- `npm run build`: PASS.
- Cloud schema static checks: PASS — 18 tables, 24 FK relationships, 16 defaults;
  no `CREATE DATABASE`, `DROP DATABASE`, user inserts, credentials, or local data.
- Credential scan of tracked configuration: PASS — only placeholders and environment
  variable references are present.
- Backend targeted regression: PASS — `BackendQaTests#dashboardAnalyticsAndAllowanceSeparatePeriodAndCurrentBalances`,
  1 test, 0 failures, 0 errors, 0 skipped.
- Backend default suite: PASS — `mvn -o test`, 41 tests, 0 failures, 0 errors, 0 skipped.
  All database-backed tests used isolated in-memory H2; no normal local or cloud
  database was accessed. The MySQL integration test was not selected.
- Regression fix: the failing assertion compared `BigDecimal.equals`, which treats
  scale as significant. The service returned the exact two-decimal calculation;
  `JsonNode.asString()` deserialized the JSON numeric node `30.00` as `30.0`.
  The assertion now uses `compareTo`, preserving the expected numerical value and
  rejecting any financial amount difference without imposing wire-format scale.
- The owner-requested Java path was unavailable in this environment. The cached
  Maven 3.10.2 distribution ran successfully with the installed Microsoft Java
  21.0.13.1 runtime at `C:\Program Files\Microsoft\jdk-21.0.13.103-hotspot`.
- Frontend lint/build remain PASS from the production validation: `npm run lint`
  and `npm run build`.

## Closure

All Phase 10.2 local checks passed. The phase is officially closed. No deployment,
cloud connection, commit, push, normal local database access, paid service, or
Phase 10.3 work was performed.

## Free-tier limitations

Render Free services can sleep and cold-start, producing slow first requests. Free
database services may sleep or have limited storage/connections. The 512 MB backend
memory limit requires the bounded pool and conservative JVM settings. In-process
scheduled jobs are not reliable while the backend is inactive, so production keeps
them disabled by default; use an external free scheduler/trigger in a later phase
if reminders become a requirement. These constraints preserve the ₹0 budget and
do not authorize paid services or card verification.

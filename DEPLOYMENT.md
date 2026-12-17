# RupeeFlow Deployment

## Production service

The current service is the unified Docker deployment at:

<https://rupeeflow-xl2e.onrender.com>

Render builds the root `Dockerfile`. The image builds the Vite bundle, packages
it into the Spring Boot JAR, and starts Java 21 with the production profile.
Render's dynamic `PORT` is used automatically.

## Required environment variables

Required secrets/configuration:

```text
SPRING_PROFILES_ACTIVE=prod
DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD
JWT_SECRET                  # at least 32 characters
TRUSTED_FRONTEND_ORIGIN     # exact HTTPS origin
```

Optional safe defaults include pool size, JDBC/Hikari timeouts, JWT lifetimes,
password-reset lifetime and `SCHEDULER_ENABLED=false`. Production uses
`rupeeflow.browser.secure=true` and TLS `VERIFY_IDENTITY`.

Never put real values in Git, screenshots, issue reports or Postman shared
variables. `.env.example` contains placeholders only.

## Release verification

Before release, verify:

1. `npm ci`, `npm run lint`, and `npm run build`.
2. `backend\mvnw.cmd -o test` with Java 21 and isolated H2 tests.
3. The executable JAR contains `index.html` and every generated asset.
4. `/api/health` reports database readiness.
5. `/`, a deep link, CSS, JavaScript and favicon return expected types.
6. Protected and unknown `/api` routes do not return the SPA shell.

Phase 10 recorded 44/44 backend tests, successful frontend verification, 11/11
owner-run live integration checks and production HTTP smoke checks.

## Reliability notes

The service uses bounded database connect/socket timeouts, a bounded Hikari
initialization window, conservative pool/thread settings and a database-aware
health endpoint. Render Free cold starts and sleeping behavior remain operational
limitations; cold-start recovery has not been claimed as independently observed.

Scheduled reminders remain disabled because an in-process scheduler cannot be
considered reliable while a Free instance sleeps. Password recovery email
delivery is not configured. Admin provisioning and verification are postponed by
the owner.

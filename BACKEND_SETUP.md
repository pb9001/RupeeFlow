# RupeeFlow Backend Setup

## Requirements

- Java 21
- Maven Wrapper
- MySQL 8
- Existing `rupeeflow` database and schema

## Environment

Use `.env.example` as a template. Set the database password and a private JWT signing secret in the process environment before starting the application. A file named `.env` alone does not set PowerShell environment variables.

```powershell
$env:DB_PASSWORD="replace-me"
$env:JWT_SECRET="replace-with-at-least-32-byte-random-secret"
$env:JWT_ACCESS_EXPIRATION_MINUTES="15"
$env:JWT_REFRESH_EXPIRATION_DAYS="30"
$env:PASSWORD_RESET_EXPIRATION_MINUTES="30"
$env:TRUSTED_FRONTEND_ORIGIN="http://localhost:5173"
$env:BROWSER_COOKIE_SECURE="false"
```

Keep actual values in the local environment. Before deployment, change the previously exposed example account password anywhere it was used. Supply manual Postman credentials through private local variables.
For production HTTPS, set `TRUSTED_FRONTEND_ORIGIN` to the exact frontend origin and set `BROWSER_COOKIE_SECURE=true`.

## Run

```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

The API listens on `http://localhost:8080/api`. The existing health endpoint remains `GET /api/health`.

## Authentication
- JSON login/register/refresh/logout remains available for Postman.
- JSON login/register returns a short-lived access token and refresh token.
- Send JSON access tokens as `Authorization: Bearer <access-token>`.
- POST `/api/auth/refresh` with `{"refreshToken":"..."}`.
- Browser login/register/refresh/logout use `/api/auth/browser/*`.
- Browser requests require `X-RupeeFlow-Session: 1` and a trusted credentialed origin.
- Browser refresh credentials use an HttpOnly `rf_refresh` cookie scoped to `/api/auth/browser`; raw refresh tokens are not returned to browser JavaScript.
- Login and password recovery are role-aware and include `role: USER` or `role: ADMIN`; public registration remains USER-only.
- JWT subjects and authenticated principals identify immutable numeric account IDs; email is not used for authorization lookups.
- Refresh secrets are stored only as SHA-256 hashes and are rotated in place on the stable refresh-session row.
- `Secure` is environment-configurable. Use `true` only with HTTPS; use `false` for local HTTP.
- `SameSite=Strict` and credentialed CORS are used. Browser POST CSRF protection requires either the custom session header or the configured CSRF matcher.
- Password reset tokens are hashed, expire, and are single-use.
- Password recovery responses do not disclose account existence or reset tokens. Password recovery email delivery is not configured.
- Password changes, resets and USER registration serialize by normalized email using an InnoDB row lock held through transaction commit/rollback. The same lock covers the case where the counterpart role row does not yet exist.

## Database compatibility

The backend uses `spring.jpa.hibernate.ddl-auto=validate` and does not modify the MySQL schema. `rupeeflow_schema.sql` is authoritative. The default test suite uses isolated H2 data and does not connect to the RupeeFlow database. The manual MySQL migration and concurrency checks are opt-in and hard-pinned to local `rupeeflow_test` with the `rupeeflow_test_user` account; the disposable legacy migration exercise is documented at `backend/src/test/resources/mysql/phase123/README.md`.

### Phase 12.3 migration and session cutover

For a **local development `rupeeflow` database still on the legacy schema** (including startup failure `missing table [email_operation_locks]`), use the [owner-approved local migration workflow](backend/scripts/LOCAL-PHASE123-MIGRATION.md). It verifies local server identity, creates and restore-checks a private backup, and requires an exact approval before applying the verified SQL. It does not modify production or `rupeeflow_test`; keep Hibernate `ddl-auto=validate`.

`backend/src/main/resources/db/migration/V12_3_email_role_identity.sql` is a manually operated MySQL 8.0+ migration. It has hard preflight/backfill/postflight guards, blocks non-ASCII/control email values for explicit normalization review, identifies the old email-only unique index from full index metadata rather than assuming its name, installs the composite key before dropping the old key, creates the InnoDB email-operation lock table, and then revokes all active refresh sessions. Run during a maintenance window with the application stopped, after a verified backup and restore rehearsal. MySQL DDL implicitly commits, so a failure can leave partial schema changes; do not blindly rerun. Restore the pre-migration backup or manually reconcile after inspecting the exact schema state.

Old access JWTs fail validation because they lack the new account-ID subject, uid and active-session binding. The migration revokes old refresh sessions so they cannot mint new-format access tokens; all users must sign in again after cutover. A schema-only rollback does not restore revoked sessions, and restoring the old email uniqueness rule requires resolving any same-email USER/ADMIN pairs first.

## Verification and troubleshooting

Use Java 21 and the Maven Wrapper:

```powershell
$env:JAVA_HOME="C:\path\to\temurin-21"
.\mvnw.cmd -o test
```

The established suite contains 44 passing tests. It covers authentication,
authorization, owner isolation, financial calculations, reports, SPA routes,
static CSS/JavaScript MIME handling, missing assets, health readiness and token
security. Frontend checks are run separately with `npm run lint` and
`npm run build`.

If startup is slow against a sleeping remote database, use the bounded production
JDBC/Hikari settings rather than bypassing readiness or weakening TLS. Production
requires `sslMode=VERIFY_IDENTITY`, schema validation and a live database for a
healthy `/api/health` response. Render Free sleeping can still delay first use.

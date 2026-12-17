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
- Refresh secrets are stored only as SHA-256 hashes and are rotated in place on the stable refresh-session row.
- `Secure` is environment-configurable. Use `true` only with HTTPS; use `false` for local HTTP.
- `SameSite=Strict` and credentialed CORS are used. Browser POST CSRF protection requires either the custom session header or the configured CSRF matcher.
- Password reset tokens are hashed, expire, and are single-use.
- Password recovery responses do not disclose account existence or reset tokens. Password recovery email delivery is not configured.

## Database compatibility

The backend uses `spring.jpa.hibernate.ddl-auto=validate` and does not modify the MySQL schema. `rupeeflow_schema.sql` is authoritative. The test suite uses isolated H2 data and does not connect to the RupeeFlow database.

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

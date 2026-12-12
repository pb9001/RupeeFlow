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
```

Keep actual values in the local environment. Before deployment, change the previously exposed example account password anywhere it was used. Supply manual Postman credentials through private local variables.

## Run

```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

The API listens on `http://localhost:8080/api`. The existing health endpoint remains `GET /api/health`.

## Authentication

- Login/register returns a short-lived access token and refresh token.
- Send the access token as `Authorization: Bearer <access-token>`.
- POST `/api/auth/refresh` with `{"refreshToken":"..."}`.
- Refresh tokens are stored only as SHA-256 hashes and are rotated on refresh.
- Password reset tokens are hashed, expire, and are single-use.
- Password recovery responses do not disclose account existence or reset tokens. Password recovery email delivery is not configured.
- CSRF is disabled because protected APIs use stateless bearer JWT authentication.

## Database compatibility

The backend uses `spring.jpa.hibernate.ddl-auto=validate` and does not modify the MySQL schema. `rupeeflow_schema.sql` is authoritative. The test suite uses isolated H2 data and does not connect to the RupeeFlow database.

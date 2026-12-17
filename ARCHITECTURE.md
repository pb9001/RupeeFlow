# RupeeFlow Architecture

## Runtime topology

The root `Dockerfile` builds the frontend first, copies `frontend/dist` into
`backend/src/main/resources/static`, then packages one executable Spring Boot
JAR. Render supplies `PORT`; the application binds to `0.0.0.0` and serves the
React shell, static assets and REST API from the same HTTPS origin.

## Backend layers

- Controllers expose authentication, browser sessions, users, core finance,
  advanced finance, analytics/reports, administration and health endpoints.
- Services implement validation, owner scoping, financial calculations,
  reporting and token lifecycle rules.
- Repositories provide JPA access to the normalized financial schema.
- Entities model users, categories, transactions, budgets, goals, challenges,
  bills, splits, notifications and authentication state.
- `GlobalExceptionHandler` returns consistent sanitized API errors.

## Frontend

React Router provides public authentication pages and authenticated finance/admin
routes. API calls use the same-origin `/api` base in production. Vite emits
hashed CSS and JavaScript assets; Spring MVC serves them with their normal MIME
types. `SpaForwardController` forwards extensionless non-API client routes to
`index.html`, while assets and unknown API paths are never converted to the SPA.

## Security boundaries

Spring Security permits only documented authentication/health/browser entry
points and public frontend resources. Backend APIs require JWT authentication
and role checks. Browser session mutations use credentialed CORS, secure
HttpOnly refresh cookies, SameSite protection, and CSRF defenses. Refresh tokens
are stored as hashes and rotated. MySQL production connections require TLS
`VERIFY_IDENTITY`; schema validation is enabled and the application does not
perform schema changes in production.

## Deployment constraints

Render Free provides limited CPU/RAM and can sleep inactive services. JDBC and
Hikari startup timeouts are bounded, pool sizing is conservative, and the health
endpoint checks database readiness. No artificial keep-alive is used. Scheduled
reminders are disabled in production.

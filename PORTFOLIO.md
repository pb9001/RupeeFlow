# RupeeFlow Portfolio Notes

## Resume bullets

- Built and deployed RupeeFlow, a full-stack personal finance platform using
  React, Spring Boot, Java 21, JPA and MySQL.
- Implemented owner-scoped financial workflows for transactions, budgets,
  savings goals/challenges, recurring bills, split expenses and analytics.
- Designed JWT authentication with refresh-token rotation, BCrypt password
  hashing, secure HttpOnly cookies, CSRF protection, credentialed CORS and role
  restrictions.
- Unified the React production bundle and Spring Boot API in one Docker image,
  including SPA deep-link routing and MIME-correct hashed asset delivery.
- Added deterministic PDF/CSV reporting, date-range validation, financial
  reconciliation rules and isolated H2-backed backend regression coverage.
- Diagnosed and fixed production startup and static-resource failures on a
  constrained Render Free instance using bounded database readiness and memory
  settings.

## Interview preparation

### Explain the architecture

Describe the single-origin Docker deployment: Vite builds the frontend, the
bundle is copied into Spring static resources, Spring Security protects `/api`,
and the SPA controller forwards only extensionless client routes.

### Explain the security model

Access JWTs authenticate API calls; refresh tokens are rotated and stored as
hashes. Browser refresh uses an HttpOnly secure cookie, while CSRF, SameSite and
credentialed CORS address browser-session threats. API authorization and admin
roles are enforced server-side.

### Explain financial correctness

Actual income and expenses drive cash flow. Savings contributions are tracked as
allocations rather than expenses, expected income is planning data, and all
queries are owner-scoped. Reports and analytics use the same date and ownership
rules.

### Explain the production incident work

The frontend initially failed because the SPA catch-all intercepted `/assets`.
Excluding that path restored normal Spring MIME handling, while a specific
missing-resource handler preserved HTTP 404 behavior. Startup work added bounded
JDBC/Hikari behavior and database-aware health reporting.

### Honest limitations

Admin provisioning is postponed, password recovery email is unconfigured,
scheduled reminders are disabled for Render Free sleeping behavior, and a true
cold-start wake/recovery observation remains outstanding.

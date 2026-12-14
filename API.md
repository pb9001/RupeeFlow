# RupeeFlow API

Base URL: `http://localhost:8080/api`

## Authentication

| Method | Endpoint |
|---|---|
| POST | `/auth/register` |
| POST | `/auth/login` |
| POST | `/auth/logout` |
| POST | `/auth/refresh` |
| POST | `/auth/forgot-password` |
| POST | `/auth/reset-password` |

## Financial APIs

User/profile: `/users/me`, `/profile`, `/income-sources`

Dashboard/transactions/categories: `/dashboard/*`, `/transactions`, `/categories`

Budgets/goals/challenges/allowance: `/budgets`, `/savings-goals`, `/challenges`, `/allowance`

Bills/splits/notifications: `/bills`, `/splits`, `/notifications`

Analytics/reports/admin: `/analytics/*`, `/reports/*`, `/admin/*`

Invalid login credentials and rejected refresh tokens return 401. Security errors include the request path.
Authenticated logout returns 204 and revokes only the caller's matching refresh token.
Forgot-password returns 200 with a generic JSON `message` for both known and unknown addresses. Email delivery still requires configuration.

## Browser authentication

Browser clients use the following cookie-authenticated endpoints:

| Method | Endpoint |
|---|---|
| POST | `/auth/browser/register` |
| POST | `/auth/browser/login` |
| POST | `/auth/browser/refresh` |
| POST | `/auth/browser/logout` |

Browser requests must include `X-RupeeFlow-Session: 1`, `Content-Type` where applicable, and a configured trusted origin. Browser responses set an HttpOnly `rf_refresh` cookie scoped to `/api/auth/browser`; they do not include the raw refresh token in JSON.

Set `TRUSTED_FRONTEND_ORIGIN` to the exact frontend origin and `BROWSER_COOKIE_SECURE=true` only for HTTPS production. Use `false` for local HTTP development. The cookie uses `SameSite=Strict` and is cleared by logout.

## JSON authentication contract

Postman and other non-browser clients continue to use `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/refresh` and `POST /api/auth/logout`.
Successful JSON login/register/refresh responses contain `accessToken`, `refreshToken`, `tokenType` and `expiresInMinutes`. The refresh token remains a JSON request field for Postman.
Browser JavaScript must use the browser endpoints instead and must not read or persist refresh tokens.

Successful participant settlement returns 201 with `id`, `splitId`, `participantId`, `transactionId`, `amount`, `settlementDate` and `remaining`.
Amounts must be positive, have at most two decimal places and fit within the unpaid share. A repeat payment with the same participant, date, amount and note returns 409 when funds remain, or 400 when it exceeds the balance. Use distinct notes for separate same-day payments of the same amount.
Invalid report dates, malformed request fields and invalid pagination return 400. Both reports require ISO dates in `from` and `to`.

## Category updates

`PUT /api/categories/{id}` returns 200 when the owner keeps the current name or chooses an available name. Names are trimmed and compared case-insensitively within the requested transaction type. An existing name on another category belonging to the caller or on a system category returns HTTP 409 Conflict with the message `Category already exists`. Another user's category name is available to the caller. Editing another user's category or a system category returns 403.

## Notifications

Both reminder jobs run daily at 09:00 Asia/Kolkata. An active budget generates a `BUDGET` warning once spending reaches its configured percentage, including exact equality. An active bill qualifies for a `BILL` reminder inside its configured reminder window, including the due date. The scheduler looks ahead at most 60 days.

`GET /api/notifications` lists the caller's notifications. They start unread. Repeating the jobs preserves read status and creates at most one warning per budget and start date and one reminder per bill and due date on sequential runs.

`PATCH /api/notifications/{id}/read` and `PATCH /api/notifications/read-all` return 204. The latter marks all of the caller's unread notifications as read. An individual read request for another user's notification returns 404.

The Java 21 Maven run passed all 21 tests. HTTP integration tests use H2 and invoke the reminder jobs directly. Live scheduler delivery and individual notification reads against MySQL still need verification.

## Example registration

Supply a private local value for the Postman variable `examplePassword` before sending this request.

```json
{
  "fullName": "Example User",
  "email": "example@rupeeflow.local",
  "password": "{{examplePassword}}"
}
```

## Example transaction

```json
{
  "type": "EXPENSE",
  "amount": 499.99,
  "categoryId": 7,
  "description": "Groceries",
  "transactionDate": "2026-12-11"
}
```

## Validation errors

Errors use:

```json
{
  "timestamp": "2026-12-11T15:35:06Z",
  "status": 400,
  "message": "Validation failed",
  "path": "/api/transactions",
  "fieldErrors": {
    "amount": "must be greater than or equal to 0.01"
  }
}
```

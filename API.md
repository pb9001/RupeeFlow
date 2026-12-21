# RupeeFlow API

Base URLs:

- Local: `http://localhost:8080/api`
- Production: `https://rupeeflow-xl2e.onrender.com/api`

All production API calls use HTTPS. JSON API access tokens are sent as
`Authorization: Bearer <access-token>`; browser session endpoints use the secure
HttpOnly refresh cookie flow documented below.

## Endpoint groups

| Group | Endpoints |
|---|---|
| Health | `GET /health` |
| Authentication | `/auth/register`, `/auth/login`, `/auth/logout`, `/auth/refresh`, `/auth/forgot-password`, `/auth/reset-password` |
| Browser sessions | `/auth/browser/login`, `/auth/browser/register`, `/auth/browser/refresh`, `/auth/browser/logout` |
| User/profile | `/users/me`, `/profile`, `/income-sources`, `/income-sources/comparison` |
| Core finance | `/dashboard/*`, `/transactions`, `/categories` |
| Planning | `/budgets`, `/allowance`, `/savings-goals`, `/challenges`, `/bills`, `/splits` |
| Notifications | `/notifications` |
| Analytics | `/analytics/overview`, `/analytics/monthly`, `/analytics/trends`, `/analytics/categories`, `/analytics/insights*` |
| Reports | `/reports/csv`, `/reports/pdf` |
| Administration | `/admin/dashboard`, `/admin/users`, `/admin/categories`, `/admin/statistics`, `/admin/health` |

Authentication, authorization, validation and date-range behavior are enforced
by the backend. Unknown `/api` paths are not SPA routes and never return
`index.html`. Password recovery returns a non-disclosing response; email delivery
is not configured.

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

## Financial summary definitions

`GET /api/dashboard/summary` accepts optional ISO `from` and `to` dates. When omitted, the period is the current calendar month through today (Asia/Kolkata). The inclusive selected period returns:

- `periodIncome`: actual income transactions dated within the period.
- `periodExpenses`: actual expense transactions dated within the period.
- `periodNetCashFlow`: `periodIncome - periodExpenses`.
- `periodSavingsContributions`: goal contributions dated within the period.

The same response separately returns current balances through today (excluding future-dated records):

- `currentCashBalance`: cumulative actual income minus cumulative actual expenses.
- `currentAllocatedSavings`: cumulative goal contributions.
- `currentAvailableCash`: `currentCashBalance - currentAllocatedSavings`.

Expected income is planning data and is never included in actual cash. Savings contributions are allocations, not expenses. Challenge progress is tracked separately and does not change cash or allocated-savings balances. An invalid `from > to` range returns 400.

`GET /api/analytics/overview` accepts optional inclusive ISO `from` and `to` dates. Both must be supplied together, be ordered, and end on or before today in Asia/Kolkata; invalid ranges return 400. Without dates it preserves the rolling 12-calendar-month window (from the first day 11 months before the current month through today). Selected-period cash-flow and contribution values follow the same definitions above. Current cash, allocated savings and available cash are always cumulative through today and do not change with the selected period.

The overview also includes:

- `incomeBySource`: actual income totals for every configured source (including inactive sources), with its active state. Expected amounts are not included.
- `unassignedIncome`: actual income transactions without an income source.
- `budgetUtilization`: budgets whose configured date windows overlap the selected reporting period. Each row distinguishes `OVERALL` from `CATEGORY`, includes its configured limit, warning threshold, status, remaining amount and utilization. Spending is measured across that budget's own date window through today (upcoming budgets have zero spending). Overlapping overall/category budgets remain separate; their limits or spending are not combined into a grand total.

`GET /api/analytics/monthly` and `/api/analytics/trends` accept the same optional date range. Without dates they return 12 calendar-month rows. For a selected range, each row covers only the included days in that calendar month; all months intersecting the range are returned, including zero-activity months. Rows contain actual `income`, `expenses`, `net` (`income - expenses`) and separate `savingsContributions`. Savings contributions are never counted as expenses.

`GET /api/analytics/categories` accepts the same optional date range. Without dates its compatible default remains the first day of the previous calendar month through today. Each expense category row includes its recorded `amount` and `percentage` of all expenses in that response period, sorted by amount descending. A category linked to historical transactions remains included even if it is now inactive.

The analytics page applies one selected period (last 12 months, current month, previous month, current quarter, current year or custom dates) to period totals, monthly trends, category analysis, source-linked actual income and expected-versus-actual income. Current-condition personalized insights and cumulative balances are labeled separately from that selected period. Presets and custom ranges never permit future dates.

`GET /api/reports/csv?from=YYYY-MM-DD&to=YYYY-MM-DD` and `GET /api/reports/pdf?from=YYYY-MM-DD&to=YYYY-MM-DD` require both ordered dates and reject future dates. They export every owner-scoped transaction in the inclusive range, including transactions linked to inactive categories. CSV is UTF-8 with the existing `Date,Type,Category,Description,Amount` columns; fields are quoted/escaped and formula-like text is prefixed defensively for spreadsheet safety. An empty CSV contains the header only. PDF includes the period, generated timestamp in Asia/Kolkata, actual period income/expenses/net cash flow, separate savings contributions, current balances through today, category totals/shares, and the complete transaction table. Long descriptions wrap, table headers repeat across pages, and pages are numbered. An empty PDF retains the summary and states that no transactions matched. Download filenames include the selected dates. Report totals reconcile with the same owner/date-scoped transaction and contribution queries used by analytics; expected income, upcoming bills and challenge progress are not exported as transactions.

`GET /api/allowance` uses current available cash, bounded by the applicable remaining budget, divided by remaining days. Current balance and allocation fields exclude future-dated transactions/contributions. The active overall budget takes precedence over category budgets to prevent double counting; where no overall budget applies, eligible category-budget balances are summed. Budget spending is counted through today. The period savings contribution field is the sum within the allowance date window. Expected income and challenge entries are excluded. The allowance is zero where available cash or applicable budget is non-positive, while `currentAvailableCash` itself may be negative.

## Expected income comparison and personalized insights

`GET /api/income-sources/comparison` compares actual income transactions linked to each source with an expected-to-date estimate. It defaults to the current month through today or accepts inclusive ISO `from` and `to` dates; both dates must be supplied together, the range must be ordered, and future dates are rejected. The response includes period actual income, actual income without a source, and per-source frequency, active state, configured amount, expected amount, actual linked amount, difference (`actual - expected`) and `expectedStatus`.

Daily expected amounts are multiplied by inclusive calendar days. Weekly amounts are prorated by `days / 7`. Monthly amounts are prorated by the number of included days in each calendar month. Monetary estimates are rounded to two decimals. The source's currently configured amount is applied across the selected period because no historical-rate or payday schedule is stored; these are planning estimates, not payroll predictions. Irregular, inactive and unconfigured sources do not receive an expected estimate or difference. An absent estimate is not zero. Actual transactions remain included in cash totals regardless of source assignment or planning status. Expected amounts never count as received income or available cash.

`GET /api/analytics/insights/personalized` returns up to five deterministic insights based on recorded current-month income, expenses, active budgets, allowance constraints and bills due within seven days. It can identify negative available cash, savings allocations exceeding non-negative cash, budget warning/overspend, recorded income below expected-to-date, dominant category spending, a lack of applicable budgets, upcoming bills and overdue bills. Links point to existing RupeeFlow pages. Occupation affects explanatory context and the insufficient-data message, not calculation rules. Upcoming bills are planning information and are not deducted from cash. The response does not use external AI or provide a financial-health score.

## Budget presentation and allowance constraints

`GET /api/budgets` returns each budget's `spent`, `remaining`, and rounded `usagePercent`, plus its configured `warningPercentage`. For a budget not yet started, spending is zero; an active budget includes eligible expenses through today; an expired budget includes expenses through its end date. UI status groups (active, upcoming, expired) do not alter budget records. Overall and category budgets can both be displayed, but allowance preserves overall-budget precedence and never sums overlapping overall/category limits.

`GET /api/allowance` and `/api/allowance/breakdown` include `limitingConstraint`: `NO_ACTIVE_BUDGET`, `AVAILABLE_CASH`, `REMAINING_BUDGET`, or `CASH_AND_BUDGET`. This identifies which input bounds the non-negative recommended daily allowance. Current cash, allocated savings, available cash, applicable remaining budget, remaining days and period contributions remain separately reported. Upcoming bills and expected income are not deducted.

## Savings goals and challenges

Savings-goal responses include `progressPercent` (capped at 100), `daysRemaining`, `overdueDays`, and `suggestedDailyContribution`. Date fields are null when no target date is configured. A suggestion is returned only for an active, incomplete goal with a target date today or later; it divides the remaining target across the inclusive days from today through the target date and never records a contribution. A past incomplete active goal reports overdue days and no suggested daily amount. Contributions above target show zero remaining and 100% progress. Cancelled status is preserved.

`GET /api/challenges/templates` returns editable 30-day increasing (₹1 + ₹1/day, ₹465 total), reverse (₹30 - ₹1/day, ₹465 total), and fixed (₹50/day, ₹1,500 total) templates, a selected-days ₹1,000 custom example, and a blank custom template.

`POST /api/challenges` accepts `customSchedule` only for `CUSTOM` challenges. Each item has a unique `dayNumber` in `1..durationDays` and a non-negative, two-decimal `plannedAmount`; omitted days are zero-amount rest days. The custom schedule total must be positive and equal `targetAmount`. Durations are limited to 365 days. New reverse schedules calculate `baseAmount - stepAmount * (dayNumber - 1)` and are rejected if any planned amount would be negative. Increasing schedules use `baseAmount + stepAmount * (dayNumber - 1)`; fixed schedules use `baseAmount` each day. These rules apply to newly created challenges; existing custom schedules are not rewritten.

Challenge responses distinguish target, total planned, and total recorded amounts, and include remaining target, progress, completed/missed/remaining day counts, today's planned amount, outstanding planned amount, and an optional suggested catch-up amount. `GET /api/challenges/{id}/entries` returns a `scheduledDate` derived from challenge start date and day number, the existing `savingDate` for the recorded date, outstanding amount, and derived state (`UPCOMING`, `DUE_TODAY`, `PARTIALLY_SAVED`, `COMPLETED`, `MISSED`, `REST_DAY`, or `INACTIVE`). Recording a day updates its saved total (it does not append another entry); actual saving dates cannot be future-dated. Missed savings may be recorded later without changing the original schedule. Catch-up guidance divides past outstanding planned amounts across remaining future positive-plan days; it is guidance only. Zero-plan days are rest days and reject positive challenge savings. Paused, cancelled, and completed challenges do not accrue missed days; the existing schema has no pause history, so after resume it cannot distinguish days missed during a pause from other past unsaved days.

Challenge status becomes completed only when recorded savings reach the configured target; elapsed time alone does not complete it. Challenge entries do not create transactions or savings-goal contributions and are excluded from current cash and allocated-savings calculations. Ownership checks apply to challenge, goal, and entry routes.

## Savings-goal and split deletion

`DELETE /api/savings-goals/{id}` transactionally deletes the caller's goal and its contribution-history rows. This releases those contributions from allocated-savings totals; it does not create, modify, or delete income/expense transactions. Another user's goal is not accessible.

`DELETE /api/splits/{id}` removes split tracking and participant rows only when the split has no settlement history. The original expense transaction remains as an ordinary transaction. A split with any settlement history returns 409 and is preserved; settlement history and reimbursement transactions are never deleted by this operation. Another user's split is not accessible.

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

Set `TRUSTED_FRONTEND_ORIGIN` to the exact frontend origin and `BROWSER_COOKIE_SECURE=true` only for HTTPS production. Use `false` for local HTTP development. The cookie uses `SameSite=Strict` and is cleared by logout. Login and password recovery require an explicit `role` (`USER` or `ADMIN`); public registration is USER-only.

## JSON authentication contract

Postman and other non-browser clients continue to use `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/refresh` and `POST /api/auth/logout`.
Successful JSON login/register/refresh responses contain `accessToken`, `refreshToken`, `tokenType` and `expiresInMinutes`. The refresh token remains a JSON request field for Postman.
Browser JavaScript must use the browser endpoints instead and must not read or persist refresh tokens.

Successful participant settlement returns 201 with `id`, `splitId`, `participantId`, `transactionId`, `amount`, `settlementDate` and `remaining`.
Amounts must be positive, have at most two decimal places and fit within the unpaid share. A repeat payment with the same participant, date, amount and note returns 409 when funds remain, or 400 when it exceeds the balance. Use distinct notes for separate same-day payments of the same amount.
Invalid report dates, malformed request fields and invalid pagination return 400. Both reports require ISO dates in `from` and `to`.

## Category updates

`PUT /api/categories/{id}` returns 200 when the owner keeps the current name or chooses an available name. Names are trimmed and compared case-insensitively within the requested transaction type. An existing name on another category belonging to the caller or on a system category returns HTTP 409 Conflict with the message `Category already exists`. Another user's category name is available to the caller. Editing another user's category or a system category returns 403.

## Recurring bills and payment history

`GET /api/bills` returns the caller's active and inactive bills with their expense category ID, next due date, and derived `dueStatus` (`UPCOMING`, `DUE_TODAY`, `OVERDUE`, or `INACTIVE`), `daysUntilDue`, and `daysOverdue`. `GET /api/bills/upcoming` includes active bills due on or before the next 30 days, including overdue bills; `GET /api/bills/overdue` returns only active overdue bills. Inactive bills are excluded from both reminder and upcoming-obligation calculations. Upcoming unpaid amounts are planning information and do not reduce cash or create expenses.

`POST /api/bills/{id}/payments` accepts the current unpaid `dueDate` occurrence. It transactionally creates exactly one expense dated on the actual payment-recording date in Asia/Kolkata, one payment-history row retaining the billing occurrence date, and advances the next due date. Repeating a recorded occurrence returns 409. Invalid, stale, inactive, or non-current occurrences are rejected without partially creating a transaction or advancing the bill. Overdue occurrences may be paid, but each successful call advances only one interval from that occurrence; missed billing periods are not silently skipped or auto-charged.

Recurrence follows chained Java calendar arithmetic: weekly bills add seven days; monthly and quarterly bills add one or three calendar months; yearly bills add one calendar year. Month-end/leap-day overflow clamps to the destination month's last valid day, and the clamped date becomes the next anchor (for example Jan 31 → Feb 28/29 → Mar 28/29; Feb 29 yearly → Feb 28). No original-anchor-day field exists, so preserving the original month-end day across every later cycle is not supported. Dates are compared using Asia/Kolkata.

`GET /api/bills/{id}/payments` returns owner-scoped payment history with the billing occurrence date, actual expense transaction date, amount, recorded timestamp and linked transaction ID. `PUT /api/bills/{id}` preserves historical payment/expense records. `DELETE /api/bills/{id}` deactivates the bill rather than physically deleting it, preserving history and linked transactions. Bill deletion is therefore archival; reactivation is available through update.

## Notifications

Both reminder jobs are scheduled daily at 09:00 Asia/Kolkata. Bill reminders include due-today, upcoming (within the bill's configured 0–60 day reminder window) and overdue active bills. A reminder look-ahead query is capped at 60 days. Each stage has its own deduplication key per bill and occurrence; repeated scheduler runs do not emit repeated identical stage alerts. Overdue alerts are emitted once per occurrence rather than every day. Inactive bills are excluded. If the application is offline at a reminder window, the next scheduler run may still create a due-today or overdue alert for an active current occurrence; upcoming windows already passed are not backfilled separately.

Active budgets produce one configured-threshold warning when recorded spending reaches the threshold, including equality, and a distinct one-per-period overspending notice when recorded spending exceeds the limit. The notification response includes a navigation `link`: budget alerts to `/budgets`, bill alerts to `/bills`, savings goal-completion alerts to `/savings`, and system alerts to `/notifications`. A savings goal completion alert is generated when recorded contributions first reach the target; expected income and upcoming unpaid bills do not generate cash or expense records.

`GET /api/notifications` lists the caller's notifications, initially unread. Repeating scheduler jobs preserves read status and creates at most one notification for each budget stage/period, bill reminder stage/occurrence, or goal completion target/progress pair.

`PATCH /api/notifications/{id}/read` and `PATCH /api/notifications/read-all` return 204. The latter marks all of the caller's unread notifications as read. An individual read request for another user's notification returns 404.

The Java 21 Maven test count is reported in the active phase verification report. HTTP integration tests use H2 and invoke reminder jobs directly. The split-settlement and recurring-payment locking regressions do not establish MySQL concurrency behavior. Actual scheduled delivery and real MySQL concurrency remain unverified and pending Phase 9.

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

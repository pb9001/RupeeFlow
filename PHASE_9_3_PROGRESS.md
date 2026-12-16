# Phase 9.3 — Live functional testing

**In progress, 15 December 2026.** Public React routes were exercised in a real browser. Authenticated end-to-end results await the isolated backend. Phase 9.2 closed with 60/60 post-fix MySQL executions; those results are historical.

## Environment and live observations

MySQL accepted TCP connections on 3306. No listener was found on 8080, 5173, 8081 or 5174 during preparation. Both test environment variables were absent in the verification process. The phase-specific Vite instance bound to 127.0.0.1:5174 with its API base fixed to http://127.0.0.1:8081/api. A fresh headless Chrome profile loaded the real React application with no request interception.

| Scenario | Expected | Observed |
|---|---|---|
| Public navigation | Links move between landing, features and about | Clicks navigated to /features, /about and back to /. All three routes rendered a main heading. |
| Public layout and theme | Theme switches and page width fits viewport | Light and dark modes verified on all three routes at 320, 390, 768, 1024 and 1440 CSS px. Document scroll width equalled client width in all 30 observations. |
| Session restore with backend offline | A recoverable error appears | Both /login and /register displayed a connection error, Retry and Sign out. The real refresh request to port 8081 returned ERR_CONNECTION_REFUSED. No session or account was created. |
| Browser diagnostics | Identify application crashes and failed requests | Zero uncaught JavaScript exceptions and zero console.error calls in the measured pass. Session refresh was the observed failed request. |

Responsive evidence covers document overflow and theme state on public routes. Detailed visual inspection, keyboard and assistive-technology behavior, authenticated layouts and real form submission remain pending.

## Pending live coverage

- Guest and user workflows: registration, login/logout, occupation onboarding, income sources, dashboard, transaction CRUD and filters, category archiving, budgets and overspending, goals and contributions, all four challenge types, allowance, recurring bill payments/history, equal/custom splits, settlements and deletion restrictions.
- Analytics and reports: date filtering, backend-to-screen reconciliation and actual CSV/PDF downloads. Notifications, profile, settings, form validation, confirmations, loading and empty states remain pending.
- Administrator workflows: dashboard, disposable user activation/deactivation, disposable default category management, statistics, health, profile and navigation. Test writes must be scoped to recorded synthetic IDs.
- No authenticated browser workflow or Phase 9.3 financial result has been verified. No application defect has been confirmed or fixed.

## Financial expectations for the live run

For a fresh account, configure expected income of INR 2,000, record INR 1,000 received, spend INR 200 directly and INR 100 on a split, receive INR 40 reimbursement, allocate INR 150 to savings and leave a separate INR 50 bill unpaid. With an INR 500 overall budget and a ten-day allowance window including today, expected income is INR 1,040, expenses INR 300, net cash INR 740, allocated savings INR 150 and available cash INR 590. Utilization is 60%, remaining budget INR 200 and daily allowance INR 20. Paying the bill once should raise expenses to INR 350, reduce cash to INR 690 and available cash to INR 540, increase utilization to 70% and reduce daily allowance to INR 15. These are independently calculated expectations. Actual API and UI values are pending.

## Owner startup

In the PowerShell terminal that already contains the two test variables:

```powershell
Set-Location -LiteralPath 'E:\RupeeFlow\backend'
if ([string]::IsNullOrWhiteSpace($env:DB_TEST_PASSWORD) -or [string]::IsNullOrWhiteSpace($env:JWT_TEST_SECRET)) { throw 'Both test variables must be set in this terminal' }
.\mvnw.cmd -o spring-boot:run '-Dspring-boot.run.profiles=mysql-test' '-Dspring-boot.run.arguments=--server.address=127.0.0.1 --server.port=8081 --spring.sql.init.mode=never --rupeeflow.browser.origin=http://127.0.0.1:5174'
```

The profile fixes the JDBC target to rupeeflow_test and the dedicated test account, validates the schema, disables scheduling and runs the database identity guard during startup. The trusted browser origin matches the dedicated frontend. Confirm successful startup before creating fixtures.

## Validation and cleanup

Default backend suite: 38 passed, zero failures, errors or skips. Frontend lint and production build passed. The production audit reported zero vulnerabilities. Git whitespace checks passed. No backend financial logic changed. No Phase 9.3 database fixtures were created. No normal-database write, dependency change or paid service was needed. Additional expenditure: INR 0.
The phase-specific frontend and temporary browser sessions were stopped. The working-tree review found only the new progress report beyond the pre-existing changes. A targeted credential-pattern scan across modified and untracked files found no matches.

## Recovery checkpoint, 16 December 2026

Phase 9.3 remains open. This entry supersedes the earlier statements that no fixtures existed and authenticated financial results were pending. The owner confirmed the previous dashboard reconciliation and actual PDF and CSV browser downloads. The retained rf93-f84bd932 directory contains both exports, the browser harness, steps 1 through 13 and fixtures.ps1. Test scripts alone do not establish that each step passed.

The December 1–15 CSV records Synthetic received (INR 1,000), Synthetic spending (200), Phase shared travel (100), Guest reimbursement (40) and Phase utility payment (50). The totals are income 1,040 and expenses 350. The owner-confirmed payment moved cash from 740 to 690 and available cash from 590 to 540. The scripts also identify Phase budget, Phase reserve and Synthetic contract. Verify current records under the exact fixture owner before further writes.

The helper identifies rf93-f84bd932-user@example.invalid (Phase93 f84bd932 User) and rf93-f84bd932-admin@example.invalid (Phase93 f84bd932 Admin). Its Promote branch checks the database and MySQL account, then updates only the exact admin email/name pair with role USER. Live IDs, existence and roles still require verification. Cleanup has not run.

MySQL80 reported Running. The health request to 127.0.0.1:8081 failed with connection refused both inside and outside the sandbox. The agent process lacked DB_TEST_PASSWORD. The mysql-test profile and startup guard were inspected, but current backend health and live database identity could not be established. No account creation, promotion, cleanup or database access occurred during recovery. Remaining live checks, final validation and closure are pending.

### Live restart check

The owner verified rupeeflow_test/rupeeflow_test_user@localhost. The agent independently received the expected health response from 127.0.0.1:8081, started Vite on 127.0.0.1:5174 and verified the served API module contains the isolated 8081 API base. The backend listener has established connections to local MySQL. Matching those connections to the test schema requires an authenticated MySQL session. The harness generated the fixture password in memory, and the agent shell lacks DB_TEST_PASSWORD. A temporary owner-side recovery helper was prepared for the exact two fixture identities. Recovery, promotion, subsequent live coverage, cleanup and final validation await execution. Phase 9.3 remains open.

The owner reported ERROR 1045 at the third MySQL password prompt. In the original helper that call was the first fixture identity SELECT. All preceding calls were read-only. This attempt therefore made zero database changes. No local fixture password files were present on inspection. Current roles and reset-token counts still need an authenticated query. The revised temporary recover.ps1 requires the inherited DB_TEST_PASSWORD, checks both exact accounts before writes, and journals each fixture recovery with Windows user-scoped encryption. Its parser check and missing-variable fail-fast check passed. Both isolated HTTP servers responded. Phase 9.3 remains open.

## Live functional results after recovery, 16 December 2026

**Open pending physical fixture cleanup.** The owner ran the reviewed helper successfully. Before any recovery writes it matched every established MySQL connection from the 8081 listener to rupeeflow_test under rupeeflow_test_user. Both exact accounts were active with zero used, live or expired reset tokens. Fresh API and browser logins independently verified USER 157 and promoted ADMIN 156. Credentials were decrypted in the owner's Windows context and kept out of test output.

| Live check | Result |
|---|---|
| Financial reconciliation | Six ledger entries total INR 1,040 income and INR 380 expenses. The later INR 30 equal split explains the increase from the earlier paid-bill snapshot. The split deletion contract retains its original expense. Net cash is INR 660. The later completed UI goal allocates INR 10, leaving INR 650 available. The December 15 analytics screen displayed 1,040 / 380 / 660 / 10, matching its date-filtered API. After regression transaction deletion, available cash returned to INR 650. |
| User operations | Verified income source management, transaction creation/edit/filter lookup/deletion, bill payment history, allowance API-to-screen agreement, scoped and overall budgets, overspending, goal allocation, all four challenge schedules and saved totals. Confirmed the UI displayed the settled split deletion error and preserved the split. Confirmed notifications marked read and the empty Unread filter, password mismatch validation, dialog focus and Escape, and user sign-out. Retained earlier registration, onboarding, reports and bill-payment evidence was reused. |
| Administrator operations | Browser login and navigation across all six admin pages. User 157 was deactivated and reactivated through exact-row confirmation dialogs and checked through the API. Dashboard and statistics counters agreed, and admin health returned UP. Blank category submission triggered required-field validation. Created, edited and archived the exact default expense category RF93 f84bd932 default, ID 63. Verified it disappeared from active categories. Saved admin profile and signed out. |
| Responsive, theme and accessibility | 140 user and 60 admin route/width/theme observations passed at 320, 390, 768, 1024 and 1440 CSS px. All retained their route, main heading and viewport width. Zero uncaught JavaScript exceptions in the measured runs. The 390 px dark dashboard screenshot showed readable metrics, actions and bottom navigation. Chrome's accessibility tree exposed the main landmark and heading. Observed a loading indicator and subsequent notifications page under network throttling. Public coverage adds 30 earlier observations. |
| Regression and automation | Default H2 backend tests 38/38 passed with zero skips. Frontend lint and production build passed. Production npm audit reported zero vulnerabilities. No new application defect was confirmed and no product change was required in this recovery run. Historical MySQL Phase 9.2 executions remain separately recorded. |

The two exact users, their owned records, the archived global category and the four DPAPI files still require physical cleanup. The reviewed temporary close-fixtures.ps1 checks database/account identity, anchors user deletions to ID, exact email and full name, and anchors global-category deletion to its ID, exact name, type, archived state and null owner. A zero surviving-ID check precedes credential file deletion. SQL cleanup requires the owner's DB_TEST_PASSWORD terminal. Additional spend INR 0. Neither isolated server was stopped.

### Restart verification before cleanup

The restarted 8081 listener runs with mysql-test active. Its startup database guard passed, the process had no command-line datasource override, and the health endpoint returned the expected response. The restarted 5174 frontend served the isolated 8081 API base. Fresh DPAPI-backed logins under the rotated JWT secret verified active USER 157 and active ADMIN 156. Cash INR 660, allocated savings INR 10 and available cash INR 650 matched the reconciled checkpoint. Prior 200 authenticated layout checks and passing automated results were retained. Physical cleanup and closure require the owner terminal holding DB_TEST_PASSWORD.

## Official Phase 9.3 closure

Closed after exact cleanup on 2026-12-16 13:45 +05:30. The test-database cleanup transaction completed. Its post-commit query returned zero surviving tracked account or global category IDs. All four temporary encrypted credential files were verified absent. The owner-started backend passed the final health check. Functional, financial, responsive and automated results are recorded above. Additional spend INR 0.

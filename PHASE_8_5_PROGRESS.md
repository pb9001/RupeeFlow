# RupeeFlow Phase 8.5 — Recurring Bills and Notifications

## 1. Existing implementation assessment

Recurring bills, payment recording, reminder scheduling, notifications, and notification read operations already existed. Bill payment was transactional, used a pessimistic bill lock, prevented a repeat payment for the same occurrence, created an expense transaction and payment-history row, then advanced the due date. `DELETE /bills/{id}` already deactivated rather than physically deleting bills, which preserved linked transactions and payment history.

The bill list did not expose a due state or category ID, and the UI did not distinguish upcoming, due-today, overdue, and inactive bills. Payment history was not available through an API or in the UI. The scheduler did not notify for overdue bills. A bill expense was dated on its scheduled due date rather than the actual date the payment was recorded. Budget alerts did not clearly distinguish a threshold warning from overspending.

Existing notification read-state synchronization and stale-request cancellation were already in place; no polling or WebSocket infrastructure was needed.

## 2. Confirmed gaps

- Bill due states, days until due, and days overdue were absent from the bill response and page.
- `categoryId` was missing from bill responses, complicating edits.
- Payment history was persisted but had no owner-scoped read API or UI.
- Overdue bills were skipped by reminders and were not surfaced in personalized insights.
- Reminder stages were not independently deduplicated.
- A recorded overdue payment was treated as if its expense occurred on the scheduled due date.
- Overspending had no distinct, amount-specific notification.

## 3. Improvements implemented

- Added derived `UPCOMING`, `DUE_TODAY`, `OVERDUE`, and `INACTIVE` bill statuses and day counts, using Asia/Kolkata dates. Bill responses now include the expense `categoryId`.
- Added owner-scoped `GET /api/bills/{id}/payments` and an overdue-bills endpoint. The payment-history UI shows the billing occurrence, expense date, amount, and linked transaction.
- Kept bill deletion as archival/deactivation. The UI explicitly explains that historical payments and transactions remain, supports editing active state, and confirms before recording a payment.
- Recorded each bill-payment expense on the actual payment-recording date; the payment-history row continues to retain the billing occurrence date. Payment and recurrence advancement remain transactional, and duplicate occurrences remain rejected.
- Added one-time-per-occurrence upcoming, due-today, and overdue reminders. Inactive bills remain excluded. Overdue reminders identify elapsed days and do not repeat on every daily scheduler run.
- Improved budget-warning wording and added a distinct one-per-period overspending notification with recorded spending, limit, and excess amounts.
- Added a deduplicated savings-goal completion notification and navigation links for bill, budget, savings, and system notifications.
- Added overdue bill obligations to deterministic personalized insights.
- Updated the bills page, dashboard bill widget, notification page, and bell to show due state, payment history, planning-only obligations, and feature navigation. Existing responsive/theme styling and same-tab notification synchronization are retained.
- Limited reminder-day requests to 0–60 to match the scheduler's supported look-ahead.

## 4. Bill recurrence rules

Supported frequencies advance one interval from the just-paid occurrence:

- Weekly: add seven days.
- Monthly: add one calendar month.
- Quarterly: add three calendar months.
- Yearly: add one calendar year.

Java calendar arithmetic clamps dates that do not exist in the destination month. The resulting clamped date becomes the next recurrence anchor; e.g., Jan 31 → Feb 28/29 → Mar 28/29, and Feb 29 yearly → Feb 28. The schema has no original anchor-day field, so preserving “last day of month” as an invariant across future cycles is not possible without a schema change.

Only the current unpaid `nextDueDate` occurrence can be paid. An overdue occurrence is allowed, but successful payment advances only one interval from that occurrence. The system does not silently skip missed billing periods, charge multiple periods, or create unpaid expenses.

## 5. Overdue payment policies

A successful payment creates exactly one expense, one bill-payment history row, and one next-due-date advance in the existing transaction. The expense is dated today in Asia/Kolkata, while history preserves the scheduled occurrence date. A duplicate occurrence returns conflict. An inactive bill, stale/non-current occurrence, or invalid date is rejected before recording. H2 tests verify a rejected request leaves no expense or history and does not advance the due date.

Overdue amounts remain planning information until the user records a payment. A recorded payment then participates once in cash, budget, dashboard, and analytics calculations as an ordinary linked expense.

## 6. Payment history and deletion policies

`GET /api/bills/{id}/payments` first verifies bill ownership and returns occurrence date, actual expense transaction date, amount, record timestamp, and transaction ID. Editing or deactivating a bill does not delete history. The existing delete endpoint remains a soft-delete/deactivation operation, avoiding foreign-key failures and historical data loss. Inactive bills are excluded from upcoming and overdue planning endpoints and reminder jobs.

## 7. Reminder scheduling rules

- Both jobs remain scheduled once daily at 09:00 Asia/Kolkata.
- The bill query considers active bills through 60 days ahead.
- Upcoming reminders use each bill's 0–60-day reminder window; due-today and overdue occurrences have their own stage.
- Deduplication keys include bill, occurrence, and stage. Repeated job invocations do not create duplicate stage alerts. A due-today alert may follow an earlier upcoming alert; an overdue alert is emitted once for that occurrence.
- Budget warning and overspending keys are distinct and scoped to budget and period start.
- If the app is offline, the next scheduler run may still create a due-today/overdue alert for the current occurrence. An upcoming window that has already passed is not separately backfilled.
- No email, SMS, WhatsApp, push service, or external scheduler was introduced.

Automated tests call scheduler methods directly. They do not prove that the configured Spring scheduler actually fired at 09:00 in a deployed environment.

## 8. Notification deduplication policies

Budget threshold warnings occur at or above the configured percentage, including equality. A separate overspending notice is generated only when recorded spend exceeds the budget limit. Each is emitted at most once per budget period and has a factual amount-specific explanation.

Bill notifications use separate keys for upcoming, due-today, and overdue stages of one occurrence. Repeated identical scheduler runs do not duplicate them. Goal-completion alerts are generated when contribution totals first reach a target and are keyed by goal, target, and recorded total. Links lead to existing budget, bill, savings, or notification pages.

Individual and bulk notification reads remain owner-scoped. The existing hook/revision mechanism keeps the page and bell synchronized after successful mutations; stale requests continue to be cancelled. No aggressive polling was added.

## 9. Financial calculation consistency

- Unpaid bills and future obligations are never subtracted from cash.
- A recorded payment creates one expense dated on the actual payment-recording day; the billing occurrence date remains separate history metadata.
- The expense is included once in eligible budget spending, period cash flow, and current cash totals.
- Expected income, savings contributions, and challenge progress are unchanged and are not treated as cash or bill payments.
- H2 regression tests confirm payment date/history behavior, duplicate rejection, failed-request rollback, and expense totals.

## 10. Files modified

- `backend/src/main/java/com/rupeeflow/backend/controller/AdvancedFinancialController.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/request/AdvancedDtos.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/response/AdvancedDtos.java`
- `backend/src/main/java/com/rupeeflow/backend/enums/BillDueStatus.java` (new)
- `backend/src/main/java/com/rupeeflow/backend/entity/BillPayment.java`
- `backend/src/main/java/com/rupeeflow/backend/entity/Notification.java`
- `backend/src/main/java/com/rupeeflow/backend/scheduler/ReminderScheduler.java`
- `backend/src/main/java/com/rupeeflow/backend/service/AdvancedFinancialService.java`
- `backend/src/main/java/com/rupeeflow/backend/service/FinancialInsightService.java`
- `backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java`
- `frontend/src/pages/user/bills/BillsPage.jsx`
- `frontend/src/pages/user/dashboard/FinancialWidgets.jsx`
- `frontend/src/pages/user/notifications/NotificationsPage.jsx`
- `frontend/src/components/navigation/NotificationBell.jsx`
- `frontend/src/services/billApi.js`
- `frontend/src/styles/finance-pages.css`
- `API.md`
- `PHASE_8_5_PROGRESS.md`

No schema, dependency, authentication, or paid-service changes were introduced. Earlier uncommitted Phase 8 work and the unrelated untracked `r` file were preserved.

## 11. Automated test results

- Java 21 Maven tests using H2 in MySQL compatibility mode: **34 passed, 0 failures, 0 errors, 0 skipped**.
- Added regressions cover weekly/monthly/quarterly/yearly recurrence, month-end and leap-year clamping, overdue one-occurrence payment, payment history and owner isolation, rejected-payment rollback, duplicate payment rejection, inactive bill handling, scheduler due stages and deduplication, overspending notices, and savings-goal completion notification deduplication/navigation.
- Existing Phase 7 authentication protections and the Phase 8.2–8.4 finance regressions also passed in the full suite.
- Frontend ESLint: **passed**.
- Frontend production build: **passed**.
- `git diff --check`: **passed**. Git emitted line-ending conversion notices for existing working-tree files only.

These are H2/in-process test results, not real MySQL verification.

## 12. Browser verification results

**Passed.** Completed a headless Microsoft Edge CDP run with an isolated temporary profile and in-memory API fixtures. All 13 reported UI scenarios passed for bill due states and summaries, payment history and confirmation, edit category retention, deactivation/history retention, notification navigation/read synchronization, dashboard values, and 390×844 mobile layouts with light/dark themes. All API requests were intercepted; there were zero live backend calls and no personal records were accessed. `PHASE_8_5_VERIFICATION.md` contains the scenario-by-scenario results and cleanup evidence.

The mock run used `--disable-web-security`; it validates UI behavior only, not CORS.

## 13. Remaining limitations

- Month-end recurrence follows chained date clamping because the existing schema does not retain an anchor day.
- Missed billing occurrences are handled one at a time; the system does not auto-create multiple charges.
- Reminder delivery while the application is offline is not guaranteed at the intended time.
- No isolated real-MySQL environment was available or used. MySQL concurrency/locking, transactional rollback on the deployed database, and preservation of payment history under MySQL remain pending Phase 9.
- Actual scheduled delivery was not observed; only direct scheduler invocation was tested.
- Real API persistence was not exercised in the browser; browser payment/deactivation actions used disposable in-memory fixtures.
- Browser CORS behavior remains unverified because web security was disabled for the mock run.

## 14. Additional expenditure

₹0. No new dependencies, paid services, or schema changes.

## 15. Final implementation verdict

The Phase 8.5 implementation, automated H2/backend/frontend checks, and isolated mock-browser verification pass. The work is ready for owner review. Real-MySQL concurrency, deployed-database behavior, actual scheduled delivery, and browser CORS remain unverified; MySQL and scheduled-delivery checks are explicitly retained for Phase 9. No Phase 8.6 work was started.

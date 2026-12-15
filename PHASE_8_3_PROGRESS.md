# RupeeFlow — Phase 8.3 Progress

## 1. Existing implementation assessment

Before this phase, RupeeFlow already had occupation profiles, configurable income sources, financial transaction records, budgets, allowance calculations, analytics, recurring bills, and basic string-based analytics recommendations. Income sources stored one current expected amount and frequency, but there was no period comparison between planning and recorded income. Recommendations were not sufficiently tied to a user's current financial conditions. Budget APIs returned spending and utilization, while the budget page did not distinguish upcoming, active, and expired budgets. Allowance responses did not identify which constraint limited the recommendation.

The existing overall-budget precedence in allowance calculations and same-scope overlapping-budget rejection were retained. No budget is automatically created or changed.

## 2. Confirmed gaps

- Expected income was not compared with source-linked actual income, and unassigned income was not separately identified.
- The income-source form offered `YEARLY`, which is not supported by the backend frequency enum.
- Insights did not provide structured, condition-specific explanations and navigation.
- Budget cards did not clearly present warning threshold status, scope, remaining amount, or temporal state.
- The allowance page did not show which of cash or remaining budget was limiting the result.
- Occupation-based recommendations were not sufficiently contextualized for accounts with no recorded activity.

## 3. Improvements implemented

- Added owner-scoped `GET /api/income-sources/comparison`, with date-range validation, per-source actuals, unassigned actual income, estimated expected income, difference, and explicit status for unavailable estimates.
- Added structured `GET /api/analytics/insights/personalized`. Deterministic insights use recorded cash, source comparisons, active budgets, spending distribution, and bills due within seven days. Messages include occupation-specific context, recorded values, and links to existing pages. New accounts receive a tailored insufficient-data message instead of an arbitrary score.
- Improved budget cards with active/upcoming/expired groups, overall/category labels, utilization, remaining or overspent amounts, and configured warning thresholds.
- Added allowance constraint reporting and an explanation of the cash, savings, remaining-budget, and remaining-days inputs.
- Updated the source-frequency selector to the supported `IRREGULAR` value. An irregular source's configured amount is described as a reference only and is not forecast.
- Kept existing notification scheduling and deduplication behavior; no new notification generation or budget mutation was introduced.
- Corrected insight classification where negative cash with zero allocated savings could be mislabeled as savings exceeding cash.

## 4. Income-frequency calculation rules

All selected dates are inclusive, and amounts are rounded to two decimal places:

- **Daily:** configured amount × number of calendar days.
- **Weekly:** configured amount × number of calendar days ÷ 7.
- **Monthly:** for each calendar month in the range, configured amount × included days in that month ÷ total days in that month; monthly segments are summed.
- **Irregular:** no expected estimate or difference is produced.

Actual income is grouped by owner, source, transaction type, and selected dates. Actual income without a source is reported separately. An absent expected amount is `NOT_CONFIGURED`, not zero. Inactive sources also have no expected estimate, but their recorded actual income remains visible. Difference is `actual - expected`.

The schema stores neither historical source rates nor payday anchors. The currently configured amount is therefore applied across the selected period as a planning estimate, not a payroll prediction. Expected income never contributes to cash balances or allowance.

## 5. Personalized insight rules

The service returns up to five rule-based insights, with severity, an explanation, a reporting period, and a link to an existing page. Rules cover:

- Negative current available cash, distinguishing this from allocations exceeding non-negative cash.
- Active budgets at their configured warning threshold, exhausted, or overspent.
- Recorded source-linked income below expected-to-date income.
- A dominant spending category when its category budget is not already signaling a warning or overspend.
- No applicable budget when the account has recorded activity.
- Active bills due within seven days, explicitly described as planning information rather than a cash deduction.
- Occupation-specific insufficient-data messages for students, professionals, business owners, freelancers, and other occupations.

No external AI, arbitrary health score, or assumed financial fact was introduced.

## 6. Budget policies

- Budget records are never automatically created or changed.
- UI states are derived from start/end dates: upcoming, active, or expired.
- Upcoming budgets show zero spending; active budgets count eligible expenses through today; expired budgets count through their end date.
- Warning status uses the configured warning percentage; overspending is shown separately.
- Overall and category budgets remain individually visible. Allowance preserves overall-budget precedence; overlapping overall and category limits are not added together.
- Existing same-scope overlap validation and notification behavior remain unchanged.

## 7. Daily allowance calculations and examples

The existing Phase 8.2 definitions are preserved:

`current cash = actual income through today - actual expenses through today`

`current available cash = current cash - goal contributions through today`

`recommended daily allowance = min(max(current available cash, 0), max(applicable remaining budget, 0)) / remaining days`

The allowance is rounded to two decimals and cannot be negative. Remaining days include today. If no active budget applies, the existing budget-based allowance policy returns zero. Expected income, challenge progress, future-dated transactions/contributions, and unpaid upcoming bills do not increase or reduce current cash.

Disposable H2 fixture example for 15 Dec 2026: current cash ₹880.00, allocated savings ₹30.00, available cash ₹850.00, remaining overall budget ₹920.00, and 17 remaining days result in ₹50.00 per day. An overlapping category budget with ₹20.00 remaining does not get added to the overall budget. With negative or zero available cash, the allowance is zero.

## 8. Expected versus actual test results

Added H2 HTTP regressions verify:

- Daily, weekly, and monthly estimates, including a period spanning calendar months.
- Multiple sources, unassigned actual income, missing estimates, irregular and inactive sources.
- Inclusive date boundaries, future-range rejection, cross-user isolation, and future transaction exclusion.
- Expected income is not treated as actual cash.
- Occupation-specific insufficient-data messages and data-driven negative-cash, overspending, source-shortfall, and upcoming-bill insights.
- Active, upcoming, and expired budget spending; warning threshold utilization; overall-budget precedence with overlapping category budgets.
- Historical and future savings contributions, period versus current calculations, no budget, exhausted budget, negative/zero available cash, last-day allowance, dashboard/analytics consistency, and future-dated income/expenses.

## 9. Files modified

**Backend**

- `backend/src/main/java/com/rupeeflow/backend/controller/AnalyticsReportController.java`
- `backend/src/main/java/com/rupeeflow/backend/controller/UserAndProfileController.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/response/AdvancedDtos.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/response/CoreDtos.java`
- `backend/src/main/java/com/rupeeflow/backend/enums/AllowanceConstraint.java`
- `backend/src/main/java/com/rupeeflow/backend/repository/TransactionRepository.java`
- `backend/src/main/java/com/rupeeflow/backend/service/AdvancedFinancialService.java`
- `backend/src/main/java/com/rupeeflow/backend/service/FinancialInsightService.java`
- `backend/src/main/java/com/rupeeflow/backend/service/IncomeComparisonService.java`
- `backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java`

**Frontend and API documentation**

- `frontend/src/components/finance/FinancialInsightsList.jsx`
- `frontend/src/components/finance/IncomeComparisonPanel.jsx`
- `frontend/src/pages/user/allowance/AllowancePage.jsx`
- `frontend/src/pages/user/analytics/AnalyticsPage.jsx`
- `frontend/src/pages/user/budgets/BudgetsPage.jsx`
- `frontend/src/pages/user/dashboard/FinancialWidgets.jsx`
- `frontend/src/pages/user/profile/ProfilePage.jsx`
- `frontend/src/services/analyticsApi.js`
- `frontend/src/services/profileApi.js`
- `frontend/src/styles/finance-pages.css`
- `API.md`

No database schema, dependency manifest, or dependency was changed.

## 10. Automated validation

- Java 21 Maven tests: **29 passed, 0 failed, 0 errors, 0 skipped**. Integration tests use disposable H2 data.
- Frontend lint: **passed**.
- Frontend production build: **passed**.
- `git diff --check`: **passed** (Git emitted only existing line-ending notices).
- Existing authentication and authorization tests were included in the Maven suite and passed. Authentication implementation was not changed in this phase.

## 11. Browser verification

Used a local browser against the already-running frontend with every API request intercepted and answered using disposable mock fixtures; no personal financial records were used.

- **Profile:** displayed source-linked expected/actual comparison and separately identified unassigned income. Fixture values included ₹1,451.61 expected, ₹2,000.00 actual, +₹548.39 difference, and ₹500.00 unassigned actual.
- **Budgets:** displayed active, upcoming, and expired groups; the 80% configured warning state and an overspent category budget were visible.
- **Allowance:** displayed ₹1,500.00 current cash, ₹200.00 allocated savings, ₹1,300.00 available cash, ₹300.00 remaining budget, five days, ₹60.00 daily allowance, and the remaining-budget limiting explanation.
- **Analytics:** displayed current and period metric labels, the mock insight, and the income comparison without a loading error.
- **Dashboard:** displayed period net flow separately from current cash, allocated savings, and available cash, plus the insight panel.
- **Theme and narrow layout:** the theme toggle changed modes. Budget, allowance, analytics, and dashboard were exercised at a requested 390-pixel viewport; the integrated browser reported a 312-pixel CSS viewport and document width 300 pixels, with no horizontal overflow on the measured pages.

These are mock-backed presentation checks, not live API or production-data tests.

## 12. Remaining limitations and risks

- Current expected source amounts are applied to historical date ranges because historical rates and payday schedules are not stored.
- Weekly/monthly frequency calculations are prorated estimates; they do not model actual payment calendars.
- Browser verification used mocked API responses. Real MySQL behavior was not exercised.
- As previously recorded, Phase 9 MySQL concurrency verification for split settlements remains pending; H2 results are not a substitute for MySQL verification.
- Live scheduled notification delivery was not tested. Existing notification and deduplication behavior was not changed.

## 13. Cost and final implementation verdict

- Additional expenditure: **₹0**.
- No paid services, external AI APIs, schema changes, or new dependencies.
- **Phase 8.3 implementation is complete** with Java 21/H2 regression coverage, frontend lint/build, and isolated mock-browser checks. Phase 8.4 has not been started.
- Treat live MySQL concurrency verification as a Phase 9 requirement; do not infer MySQL behavior from the H2 suite.

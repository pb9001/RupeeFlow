# RupeeFlow — Phase 8.1 Advanced Feature Gap Analysis

- **Review date:** 2026-12-15
- **Reviewed commit:** `6949f64` (`main`)
**Scope:** Static review of backend/frontend source, `rupeeflow_schema.sql`, `API.md`, `BACKEND_STATUS.md`, `PHASE_7_FINAL_REPORT.md`, and repository tests. No application source, schema, personal records, or credentials were changed or accessed.

## 1. Executive summary

RupeeFlow already has broad advanced-finance support: occupation onboarding, multiple income sources, expected-income planning, budgets, allowance calculations, savings goals and challenges, recurring bills, notifications, split settlements, analytics, and CSV/PDF exports are connected through Spring Boot APIs and React pages. The schema contains corresponding tables and ownership relationships. Existing Maven documentation reports 21 passing tests, including H2 HTTP workflow, settlement, budget/bill reminder, and report-content coverage.

Phase 8 should therefore be a **targeted correctness and usability pass**, not a feature rebuild. The most material code-confirmed issues are:

1. Deleting a goal that has contributions and deleting a split that has participants are exposed by the UI but conflict with existing foreign keys; their service methods do not remove dependent rows.
2. The bill reminder job deliberately skips past-due bills. Upcoming-bill data can include past-due bills, but the UI does not distinguish them as overdue.
3. `CUSTOM` challenges calculate the same fixed daily amount as `FIXED`; no custom day-by-day schedule or missed-day state exists.
4. Savings-aware balances combine period-limited income/expenses with all-time contributions, which can make current-period available cash and allowance misleading.
5. Expected income is stored and actual transactions can be linked to an income source, but there is no expected-versus-actual comparison. Existing insights are generic thresholds rather than occupation-aware analysis.
6. Split settlement concurrency required verification. Further inspection for Phase 8.2 confirmed that `SplitParticipantRepository.findByIdAndSplitExpenseId` already uses a pessimistic write lock and `settle` reads the aggregate after acquiring it; the original concern that no participant lock existed was overstated.

No paid service or dependency is needed. The highest-value work is to fix data integrity and financial-calculation consistency, clarify overdue bills, and add narrow regression tests. Existing UI patterns and the current schema can support most of that work. Do not start Phase 8.2 until the owner approves this report.

## 2. Current advanced-feature inventory

**Status meanings:** COMPLETE = implementation is present and coherent at the reviewed source level; NEEDS IMPROVEMENT = implemented but with a confirmed correctness or usability shortfall; PARTIALLY IMPLEMENTED = meaningful parts exist, but a requested behavior is absent; MISSING = no implementation found; REQUIRES VERIFICATION = implementation exists, but its runtime/deployment behavior is not established by the reviewed evidence. An absent live test is not treated as an absent implementation.

### Personalized financial experience

| Feature | Backend | Frontend | Database / API | Test evidence | Status and finding |
|---|---|---|---|---|---|
| Occupation-based recommendations | `UserAndProfileService.recommendations` returns occupation-specific lists. | Occupation onboarding and recommendation step; profile page displays/edit occupation. | `financial_profiles.occupation`; `GET/PUT /profile`, `GET /profile/recommendations`. | General profile workflow is in `BackendQaTests`; no per-occupation recommendation assertions identified. | **COMPLETE** for static recommendations. Lists are curated strings, not adaptive advice. |
| Student pocket-money management | Income sources plus income transactions support expected and actual pocket money. | Student source suggestions include pocket money; income-source selection is available when entering income. | `income_sources`, `transactions.income_source_id`; income-source and transaction APIs. | Broad finance workflow exercises profile and sources, not student-specific behavior. | **COMPLETE** for recording/planning; not a separate pocket-money ledger. |
| Professional salary management | Income-source and transaction model supports salary and recurring expected amount. | Salary suggestions and optional expected amounts; transaction form permits source linkage. | Same income source and transaction tables/APIs. | Generic finance workflow only. | **COMPLETE** for recording/planning. No payroll or automated salary import (not recommended). |
| Business/freelance income | Multiple named income sources, frequencies including `IRREGULAR`, and linked actual income transactions. | Business/freelance source suggestions and source management. | Same tables/APIs; source ownership is checked. | No occupation-specific business/freelance tests identified. | **COMPLETE** for manual tracking; no invoice, tax, or business-accounting workflow. |
| Multiple income sources | Create, update, deactivate, list; optional primary source. | Onboarding permits multiple sources; profile page manages sources. | `income_sources` table and `/income-sources` endpoints. | Source creation is part of the documented finance workflow. | **COMPLETE**. |
| Personalized financial insights | `/analytics/insights` applies a small fixed set of aggregate-income/expense rules. | Dashboard and Analytics display returned strings. | Transaction aggregates; analytics endpoints. | No dedicated insight assertions identified. | **PARTIALLY IMPLEMENTED**: insights exist but are not occupation-aware or personalized beyond aggregate totals. |
| Expected versus actual income | Expected amount/frequency stored; actual income transactions may reference a source. | Expected amounts explicitly described as planning-only; income form offers source linkage. | Existing columns and APIs are sufficient for basic comparison. | No variance/forecast tests identified. | **PARTIALLY IMPLEMENTED**: source data and linkage exist, but there is no frequency normalization, comparison, variance, or UI. |

### Smart budgets and daily allowance

| Feature | Backend | Frontend | Database / API | Test evidence | Status and finding |
|---|---|---|---|---|---|
| Overall and category budgets | CRUD; optional expense category; spending is aggregated for the budget period. | Create/edit/delete and scoped budget cards. | `budgets`; `/budgets`. | Finance workflow tests overall and category budgets. | **COMPLETE**. |
| Budget utilization | Returns spent, remaining and usage percent. | Cards, progress display and dashboard widget. | Budget response fields. | Tests verify budget spending in the finance/reminder workflows. | **COMPLETE**; over-100% values are intentionally represented as overspending and capped visually. |
| Overspending warnings | Daily scheduler warns at/above configured threshold; notification dedupe key includes budget and period start. | Budget card shows warning/overspent state; notifications are listed/read. | `notifications` unique `(user_id,deduplication_key)`; scheduler and notification APIs. | H2 test covers below/equal threshold, user isolation, repeated runs and read preservation. | **COMPLETE** in implementation; live MySQL scheduler delivery remains **REQUIRES VERIFICATION** per `BACKEND_STATUS.md`. |
| Remaining daily allowance | Actual income less expenses and savings allocation, bounded by available budget and remaining days. | Dashboard widget and dedicated breakdown page explain the formula. | `/allowance` and `/allowance/breakdown`; existing transaction, budget and contribution tables. | Finance workflow verifies a representative allowance calculation and overlap behavior. | **NEEDS IMPROVEMENT**: period cash flow is combined with all-time contributions (see confirmed defects). |
| Overlapping budgets | Rejects overlapping ranges for the same scope; permits overall/category scopes to overlap. Allowance prefers the overall budget when one applies to avoid double counting. | Budget form permits overall and category scope; duplicate/overlap conflict is surfaced. | Existing date and category fields/indexes. | Workflow tests overall and category budget coexistence and expected allowance result. | **COMPLETE** for current documented overlap policy. Explain policy in UI/API if users expect an additive result. |
| Budget recommendations | No history-based amount recommendation or dedicated endpoint found. Occupation suggestions mention budgets but do not calculate one. | No budget-recommendation surface found. | No additional schema required to calculate a recommendation from transaction history. | None identified. | **MISSING** as an automated recommendation. Optional, not a Phase 8 prerequisite. |

### Savings goals and challenges

| Feature | Backend | Frontend | Database / API | Test evidence | Status and finding |
|---|---|---|---|---|---|
| Goal progress and target dates | Contributions summed against target; optional target date and status returned. | Progress cards, target dates, edit and status controls. | `savings_goals`, `savings_contributions`; goal/contribution endpoints. | Finance workflow covers contribution and balance; no target-date boundary tests identified. | **COMPLETE** for core tracking. |
| Contribution history | List/add/delete with amount, date and note. | Contribution modal shows history and supports add/remove. | Contribution table and subresource endpoints. | Finance workflow checks a contribution and listing; documented live MySQL flow included savings. | **COMPLETE** for CRUD and history. |
| Increasing, reverse and fixed challenges | Planned entries are pre-generated from type/base/step; saved values and completion status are tracked. | Template selector, schedule, actual saving entry, pause/resume/status controls. | `saving_challenges`, `challenge_entries`; challenge endpoints. | `financeWorkflowBalancesAndReportContents` exercises all four enum types, completion and entry removal. | **COMPLETE** for increasing/reverse/fixed calculations at source level; test checks status flow, not every planned-amount sequence. |
| Custom challenge schedule | `CUSTOM` falls through to the same `baseAmount` per day as `FIXED`. | Custom is selectable, but form only accepts base and step amounts; there is no per-day schedule editor. | Challenge rows store base/step, and each entry stores one planned amount; no custom schedule input contract. | Enum type is exercised, but custom schedule behavior is not tested. | **PARTIALLY IMPLEMENTED**: a `CUSTOM` type exists, but a custom schedule is not implemented. |
| Missed-day handling | Empty entries remain at zero; no missed/skipped state, grace rule or catch-up rule. | Schedule shows amount saved; no missed-day state or workflow. | Entry table has saved amount and completion timestamp only. | None identified. | **MISSING**. |
| Completion tracking | Challenge is marked complete once aggregate saved reaches target; goal completion is set on contribution. | Completed status/progress shown. | Status columns and entry/contribution rows. | Challenge completion/reset is covered; not goal target reduction or manual challenge status edge cases. | **NEEDS IMPROVEMENT**: goal edits do not recalculate completion when the target changes; challenge recording/status behavior is not constrained to active challenges. |
| Savings allocation accuracy | Dashboard/analytics/allowance subtract goal contributions, but not challenge entries; contribution aggregation is all-time. | Goal and challenge totals are presented separately; allowance describes savings allocation. | Contributions are separate from transactions and challenges; no shared allocation ledger. | Representative same-period allowance is tested, but historical period mismatch and challenge interaction are not. | **NEEDS IMPROVEMENT**: define and consistently apply the allocation period/source; challenge entries should not silently be treated as cash movements. |

### Recurring bills and notifications

| Feature | Backend | Frontend | Database / API | Test evidence | Status and finding |
|---|---|---|---|---|---|
| Upcoming payments | Lists active bills due through 30 days, including overdue dates because only the upper bound is applied. | Dashboard widget lists the returned bills; Bills page lists all bills. | `/bills/upcoming`, `/bills`. | Bill flow exercised, but overdue presentation is not tested. | **NEEDS IMPROVEMENT**: distinguish overdue from upcoming in response/UI. |
| Reminder scheduling | Daily 09:00 Asia/Kolkata job; due date and reminder-window boundary included; lookahead capped at 60 days. | Notification bell and page display reminders. | `recurring_bills`, `notifications`, scheduler. | H2 invokes both jobs, tests the boundary and asserts schedule metadata. | **COMPLETE** in code; actual live scheduler delivery is **REQUIRES VERIFICATION**. A configured reminder window over 60 days is effectively capped at 60. |
| Overdue bills | Bill can be marked paid against current `nextDueDate`. Scheduler explicitly skips dates before today. | No overdue badge/state; page shows “Next due” only. | `next_due_date` supports overdue comparison. | No overdue reminder/presentation test identified. | **PARTIALLY IMPLEMENTED**: overdue payment is possible, but overdue identification/reminder is absent. |
| Recurring due dates | Payment creates one expense and advances due date by frequency. | “Mark paid” uses the current next due date. | `bill_payments` unique `(bill_id,due_date)` and unique transaction id; payment endpoint. | Sequential duplicate payment is tested. | **COMPLETE** for advancing a paid occurrence. Month-end anchoring (e.g. Jan 31 recurrence) is not specified/tested and merits a narrow policy test. |
| Duplicate-payment prevention | Bill is locked for payment; occurrence has unique DB constraint; rejects already-recorded occurrence. | One mark-paid action; busy handling. | Unique constraint plus payment records. | Sequential duplicate returns expected conflict in H2. | **COMPLETE** at implementation level; concurrent MySQL operation is not separately verified. |
| Budget alerts | Generated by the same budget-warning job and exposed through notification APIs. | Budget warnings shown inline and in notification surfaces. | Notification type and deduplication key. | H2 tests exact threshold and dedupe. | **COMPLETE** in implementation; live delivery pending. |
| Notification synchronization | Backend read/read-all persists state. Client revision event causes same-tab consumers to refresh; bell refreshes when opened. | Bell and notifications page share a notification hook. | `is_read`, `read_at`, unique dedupe key. | H2 covers read/read-all and repeated jobs preserving read state. | **NEEDS IMPROVEMENT**: no push/poll/cross-tab update for newly generated notifications or read state; updates are eventually refreshed on opening/loading. |
| Notification deduplication | Keys unique per user and per budget period/bill due occurrence; reads existing key before insert. | Displays returned notifications. | Unique key in schema. | Sequential repeated scheduler runs are covered. | **COMPLETE** for sequential runs; multi-instance race behavior is not verified. |

### Split expenses

| Feature | Backend | Frontend | Database / API | Test evidence | Status and finding |
|---|---|---|---|---|---|
| Equal and custom splits | Equal splits round participant shares to cents and assign the residual to owner; custom shares must total the expense with owner share. | Create form supports equal/custom and participant names/shares. | Split, participant and transaction tables; create endpoint. | Finance/API workflow covers creation; settlement test uses equal split. | **COMPLETE** for core arithmetic; add edge tests for cent remainders/custom totals. |
| Partial settlements | Amounts create reimbursement income and reduce participant pending balance. Exact duplicate settlement is rejected; the participant lookup uses a pessimistic write lock before aggregate calculation. | Supports amount/date/note and refreshes the split. | `split_settlements` and linked income transactions. | `settlementCreatesOneReimbursement` covers sequential partial, duplicate, overpayment and owner scoping. | **REQUIRES VERIFICATION**: H2/MySQL concurrent behavior was not established by the original sequential test. |
| Pending reimbursements/outstanding balances | Paid is summed; pending is share minus paid, clamped to zero. | Split cards and participant detail show paid/pending/outstanding. | Settlement rows are tied to participants. | Sequential workflow verifies full settlement and remaining. | **COMPLETE** in sequential usage. |
| Financial accuracy and delete behavior | Settlement creates one income transaction; split creation creates one expense transaction. Deletion removes only the split entity. | Split delete is offered directly from a card. | Participant/settlement foreign keys restrict parent deletion; linked transactions are separate. | No deletion-with-participants/settlements test identified. | **NEEDS IMPROVEMENT**: split deletion conflicts with child foreign keys and can leave the linked expense orphaned if made to succeed without a deliberate ledger policy. |

### Analytics and reports

| Feature | Backend | Frontend | Database / API | Test evidence | Status and finding |
|---|---|---|---|---|---|
| Monthly trends | Returns 12 calendar-month income/expense/net series. | Recharts monthly bar chart. | `/analytics/monthly` and `/analytics/trends`. | Finance workflow validates totals/reports; no month-boundary/future-date test identified. | **COMPLETE** for trend display; month-by-month accuracy needs edge coverage for future-dated transactions. |
| Category-wise spending | Groups expenses from the first day of the previous month through today. | Spending pie chart and dashboard breakdown. | Existing transaction/category queries; `/analytics/categories`. | Basic spending data is covered in workflows, not date-window semantics. | **NEEDS IMPROVEMENT**: the window is implicit and spans partial current plus prior month; no user date filter. |
| Income versus expenses | Monthly and overview aggregates are available. | Monthly chart and analytics summary. | `/analytics/overview`, `/analytics/monthly`. | Reported finance workflow verifies transaction totals. | **COMPLETE** for aggregate comparisons; savings-adjusted available cash has a period mismatch noted above. |
| Savings performance | Overview reports allocated contributions; goal and challenge pages show their own progress. | Goal/challenge progress cards. | Contributions and challenge entries are separate stores. | Goal contribution and challenge progress receive representative workflow coverage. | **NEEDS IMPROVEMENT**: analytics does not provide period-filtered savings performance or reconcile challenge entries with goal allocations. |
| Financial insights | Fixed rules based on income, expenses and available cash. | Dashboard/Analytics list. | `/analytics/insights`. | No dedicated logic/edge assertions identified. | **PARTIALLY IMPLEMENTED**: generic insights exist; personalization and broader insight coverage are absent. |
| Analytics date filters | Analytics service uses implicit windows; no `from`/`to` parameters on analytics endpoints. | Analytics page has no date controls. | Reports accept `from`/`to`; dashboard has optional dates. | Report range validation is tested. | **MISSING** for analytics-specific user-selected date filters. Reports are not missing filters. |
| PDF/CSV reports | Exports transaction records for an ISO date range; CSV protects formula-like cells. | Download controls and date inputs. | `/reports/pdf`, `/reports/csv`; no new schema. | H2 checks CSV escaping, PDF signature and PDF text/content. `API.md` documents invalid date behavior. | **COMPLETE** for core export. |
| Empty-data handling | CSV emits header; PDF emits title/range and an empty table. Analytics returns empty lists/zero aggregates. | Analytics has empty chart/category states; report download remains available. | No special schema. | Empty-report response shape is not explicitly asserted. | **COMPLETE** by implementation; targeted empty-data test is optional. |
| Calculation accuracy | BigDecimal aggregation and transaction-scoped report output are used. | Amounts formatted for display. | Decimal columns and API amounts. | Representative finance totals and report contents tested; no full date/rounding matrix. | **NEEDS IMPROVEMENT** for savings-period consistency, challenge scale validation and concurrent settlement integrity. |

## 3. Backend implementation assessment

- Controllers and service classes exist for profiles/income, budgets, goals/contributions, challenges, allowance, bills, splits, notifications, analytics and reports.
- Authenticated financial services resolve the caller and use owner-scoped repository queries for the main resources. Transaction-to-income-source association is optional and ownership-checked.
- Calculations generally use `BigDecimal`; reports accept explicit date ranges and CSV output applies formula-injection escaping.
- `ReminderScheduler` is enabled and scheduled daily in the Asia/Kolkata zone. It covers budget warnings and bill reminders, with budget/bill notification keys.
- Important exception: `deleteGoal` and `deleteSplit` do not delete dependent rows or define a safe archive policy. The corresponding child foreign keys do not cascade in the SQL schema.
- Challenge entry APIs accept a caller-supplied saving date and saved amount without a defined missed-day or per-day custom-schedule rule. Amount validation for challenge base/step/saved fields is less strict about decimal scale than budget/goal/settlement requests.
- Split settlement uses a transaction and an existing pessimistic participant lock before checking remaining balance. Concurrent regression coverage and MySQL verification are still needed.

## 4. Frontend implementation assessment

- The user application has dedicated pages/widgets for budgets, allowance, savings, challenges, bills, splits, analytics, reports, profile/income sources, and notifications.
- Onboarding and profile flows are connected to backend data. Income sources can be created, edited and deactivated; transactions can associate actual income with a selected source.
- Budget utilization, goal progress, challenge progress, settlements and report downloads are presented from backend responses. Empty states and common loading/error states exist.
- The bill UI labels all dates as “Next due”; it does not identify overdue items. The dashboard calls the upcoming API but likewise displays only “Due”.
- The challenge UI offers `CUSTOM` as a type but exposes only base/step input, not a custom schedule. It does not show missed days.
- The frontend package has lint/build scripts but no test script, and no frontend test files were found in the reviewed source tree. No automated browser/page matrix is claimed here.
- `API.md` documents endpoint groups and important contracts, but does not provide a complete per-feature request/response reference for all advanced endpoints.

## 5. Database and API support

`rupeeflow_schema.sql` contains the required financial-profile, income-source, transaction, budget, savings-goal/contribution, challenge/entry, recurring-bill/payment, split/participant/settlement, and notification tables. Decimal money columns use `DECIMAL(15,2)`; key constraints cover positive amounts, valid ranges/enums, bill occurrence uniqueness, and notification deduplication.

The existing schema is sufficient for most Phase 8 recommendations. In particular:

- Expected income and actual income linkage already exist.
- Goal contribution history and challenge day entries already exist.
- Bill occurrence and notification idempotency keys already exist.
- Budget scope and period are represented.

The schema has no `ON DELETE CASCADE` on goal contributions, split participants/settlements, or challenge entries. This matches the explicit delete failures/gaps rather than silently deleting financial history. Prefer a deliberate transactional deletion/archive policy; if the owner chooses database-level cascading, treat that as a reviewed schema change with migration and retention implications.

`API.md` lists endpoint groups and documents key authentication, settlement, report, and notification contracts. It records that live scheduler delivery and some MySQL verification remain pending. The report does not call APIs or access the running services; runtime/live behavior remains unverified in this audit.

## 6. Existing test coverage

Repository tests comprise 21 reported passing Maven tests (as recorded in `BACKEND_STATUS.md` and `API.md`): 16 `BackendQaTests`, 3 JWT tests, 1 token-hash test, and 1 application context test. H2-backed HTTP tests include:

- Profile/source and transaction finance workflow.
- Overall/category budgets, allowance and totals.
- All four challenge type values, completion and entry removal.
- Duplicate bill occurrence payment.
- Budget/bill scheduler threshold/window, read-state preservation, dedupe and ownership.
- Partial/repeated/over-limit settlements and reimbursement transaction count.
- CSV injection escaping, PDF signature/content and invalid report date checks.
- Security/session and category behavior unrelated to this feature audit.

Coverage gaps directly relevant to Phase 8 include: historical contribution period arithmetic, challenge planned-amount values and custom schedules, missed-day rules, goal deletion with contributions, split deletion with participants/settlements, concurrent settlement limits, month-end bill recurrence, overdue bill behavior, analytics date windows/empty outputs, and per-occupation recommendations/insights.

Previously documented checks also report frontend lint/build passed and a production dependency audit with zero vulnerabilities. Those are historical project results, not rerun as part of this read-only audit.

## 7. Confirmed defects and material gaps

### Confirmed from source/schema

1. **Goal delete with history fails integrity constraints.** `deleteGoal` calls `goals.delete(g)` directly. `SavingsContribution` has a non-null goal foreign key; the SQL FK has no cascade and the entity has no child-removal mapping. The UI offers deletion and says contribution history will be deleted. No dependent-row cleanup exists.
2. **Split delete with participants fails integrity constraints.** `deleteSplit` calls `splits.delete(s)` directly while participants reference the split and settlements reference participants. The UI exposes this action. The linked expense transaction also requires an explicit financial-retention decision.
3. **Overdue reminders are skipped.** `processBillReminders` explicitly continues when `nextDueDate` is before today. The upcoming endpoint may return such bills but the interface does not label them overdue.
4. **Custom challenge is not a custom schedule.** `planned` treats `CUSTOM` and `FIXED` identically; the request/UI has no daily schedule input.
5. **Available cash/allowance period mismatch.** Dashboard and analytics sum income/expenses over their selected or displayed period, then subtract `sumByUser` contributions over all time. Old contributions can therefore reduce a current month/12-month available-cash result even though the income/expense window excludes the corresponding historical cash flow.
6. **No expected-versus-actual calculation.** Expected amount and frequency are saved and transactions may reference the source, but no normalization, comparison endpoint, variance, or view exists.
7. **Split settlement concurrency needs regression evidence.** The settlement service calls a repository method annotated `PESSIMISTIC_WRITE` before reading `sumByParticipant`, so code inspection shows the intended serialization is present. The original Phase 8.1 assessment missed this lock. Concurrent H2 verification is added in Phase 8.2; production MySQL concurrency remains a separate verification item.
8. **Goal status can go stale after target edits.** `updateGoal` changes target/status but does not recalculate status from the existing contribution total. Lowering the target below contributed funds can leave an `ACTIVE` goal showing fully funded.
9. **Analytics has no selectable date range.** Analytics endpoints/page use implicit fixed windows; date filters exist for reports and dashboard, not for the analytics page.

### Gaps, not claims of broken existing behavior

- Income recommendations and financial insights are static/rule-based, not adaptive.
- No explicit missed-day/challenge grace or catch-up policy exists.
- Challenge values are tracked separately from savings-goal contributions and transaction cash flow; their effect on allocated cash is undefined.
- Notification clients refresh on load/open or local read actions; there is no real-time push or cross-tab notification synchronization.
- No history-based budget recommendation exists.
- The bill reminder job's 60-day query cap is narrower than larger configured reminder windows.
- Monthly recurrence date anchoring at month end is not specified by API docs or test coverage.

## 8. Recommended improvements and priority

| Priority | Recommendation | User/financial value | Security / maintainability | Effort |
|---|---|---|---|---|
| **High** | Resolve goal and split deletion semantics. For goals, remove contributions transactionally or use a reviewed archive policy. For splits, define behavior for unsettled versus settled records and linked transactions; return a clear conflict rather than an unhandled integrity error. Add focused regression tests and confirmation/error UX. | Prevents failed actions and protects ledger accuracy/history. | Keeps referential integrity explicit; no new dependency. | 1–2 days |
| **High** | Make savings-aware period math consistent. Define whether “available cash” means period net flow or account-wide cash less lifetime allocations; align SQL aggregate windows, labels and tests. Keep expected income excluded from actual cash. | Correct allowance and available-cash decisions. | Centralized calculation/test improves maintainability. | 1–2 days |
| **High** | Verify existing participant pessimistic locking with a concurrent integration test; change the locking implementation only if the regression test demonstrates a gap. | Prevents reimbursement overpayment. | Existing Spring/JPA/MySQL capabilities; no service/dependency cost. | 0.5–1 day |
| **High** | Add overdue state to bill response/page and a deliberate overdue reminder policy. Test due-today, past-due and paid occurrences. Do not silently treat an overdue bill as a future reminder. | Makes due obligations visible and reduces missed payments. | Reuse existing bill/notification tables and scheduler. | 1–2 days |
| **Medium** | Add goal target/status recalculation and tests for lowering/raising targets and adding contributions to cancelled/completed goals. Clarify permitted transitions. | Prevents misleading progress/completion. | Existing schema and APIs; small scoped logic. | 0.5–1 day |
| **Medium** | Complete expected-versus-actual income: normalize expected frequency to a selected period, aggregate actual linked income transactions for the same source/date window, and display variance with clear “planning estimate” labels. | Useful budgeting signal for salary, pocket money and irregular income. | Existing source/transaction columns; likely no schema/dependency change. | 2–3 days |
| **Medium** | Improve insights with a small deterministic rule set and occupation context, explain each threshold and suppress misleading insights for insufficient data. Avoid paid AI. | More useful personalized experience with predictable calculations. | Plain Java rules; no new service or dependency. | 2–3 days |
| **Medium** | Decide challenge policy before adding complexity: either rename `CUSTOM` to fixed/customized parameters and document it, or add explicit daily planned amounts; define missed-day/catch-up/completion behavior. Add planned-amount and date-boundary tests. | Makes challenge type and savings progress truthful. | A daily schedule payload can use existing entry rows, but persistence/API shape may require a schema or DTO change. | 1–3 days |
| **Medium** | Add analytics `from`/`to` filters (or clearly label fixed windows) and reconcile category period semantics; add boundary and empty-data tests. | Improves reportability and avoids ambiguous partial-month charts. | No schema/dependency required. | 1–2 days |
| **Optional** | Add budget suggestions based on user-controlled historical averages and show them as optional estimates, not advice. | Convenience, but not required for sound budget tracking. | Existing data; avoid overfitting sparse history. | 1–2 days |
| **Optional** | Add push/poll/cross-tab notification synchronization only if user experience warrants it. Current open/reload refresh is adequate for a zero-cost first release. | Faster notification visibility. | Adds coordination complexity; no paid service needed but unnecessary at current scope. | 1–3 days |
| **Optional** | Add explicit overdue/recurrence/notification sections to API docs and policy notes after behavior is approved. | Better developer and user clarity. | No runtime risk. | 0.5 day |

**No dependency additions or paid services are recommended.** High-priority fixes can use current Java 21, Spring Data JPA, MySQL constraints/transactions, React and the existing test stack. A database migration is **not inherently required** for the high-priority items if transactional child cleanup and existing entry tables are used. A custom daily challenge schedule may require an API/DTO change and could use existing challenge-entry planned amounts; assess whether entries are fully server-owned before deciding if a new schema field is needed. Any cascade migration must be reviewed separately.

## 9. Estimated effort

Estimates are for one developer familiar with the existing code, including focused backend tests and minimal UI/API updates. They exclude owner acceptance and any production rollout:

- High-priority integrity/correctness work (deletion semantics, period arithmetic, settlement locking, overdue state): **4–7 developer-days**.
- Medium-priority experience work (income variance, deterministic personalized insights, challenge policy, analytics filters): **5–9 developer-days**, depending on challenge policy and whether custom schedule input is approved.
- Optional budget suggestions/notification cross-tab enhancements: **1–4 developer-days**.
- Phase 8.7 final targeted verification and report update: **1–2 developer-days**.

The estimates are not additive commitments; Phase 8.2–8.6 should be narrowed to the approved items below.

## 10. Recommended Phase 8 roadmap

### Phase 8.2 — Personalized financial insights

- Do **not** rebuild onboarding, profile, income-source management, or occupation recommendations; those are implemented.
- Add expected-versus-actual income only: normalize expected source amounts by frequency to the selected window, compare to actual linked income transactions, and show variance in profile/analytics.
- Replace or extend the generic insight rules with a small, explainable, occupation-aware set using existing actual transactions. No AI API.
- Add backend tests for missing/zero income, irregular sources, source linkage, and date-window accuracy; add focused UI validation for empty data.
- **DB/dependency/security:** no new dependency or paid service; existing schema appears sufficient. Enforce owner scoping on aggregate queries.
- **Estimate:** 3–5 days. This subphase is **partially implemented**, not a full rebuild.

### Phase 8.3 — Smart budgets and daily allowance

- Preserve existing overall/category budgets, utilization, warning threshold, overlap protection and allowance interface.
- Fix and document the savings allocation/time-window definition before extending allowance formulas.
- Add focused tests for overlapping overall/category scopes, no budget, overspending, zero/negative available cash, historical contributions and period boundaries.
- Budget recommendations are optional; defer unless owner prioritizes them.
- **DB/dependency/security:** no schema/dependency changes expected.
- **Estimate:** 1–2 days. Most of this subphase is **complete**; implement only the math clarification/fix and tests.

### Phase 8.4 — Savings goals and challenges

- Fix goal target/status recalculation and deletion with contribution history.
- Choose whether `CUSTOM` means a fixed custom amount or a truly custom per-day schedule; implement only the approved definition.
- Define missed-day, catch-up, pause/cancel and completion behavior before changing challenge status rules.
- Add precise tests for increasing/reverse/fixed planned values, zero/missed days, target edits, contributions and delete behavior.
- Keep challenge entries distinct from real cash transactions unless the product owner approves an explicit allocation/ledger linkage.
- **DB/dependency/security:** no dependency. Goal delete can be fixed in service transactionally; a cascade schema change is optional and requires migration review. Custom schedule changes may need an API shape change; existing entries may suffice.
- **Estimate:** 2–4 days. Goal progress/history and basic challenge types are **implemented**; missed-day/custom semantics need work.

### Phase 8.5 — Recurring bills and notifications

- Add overdue display and an approved reminder behavior for past-due occurrences; retain existing duplicate-payment protection and due-date advancement.
- Decide how month-end recurrence should behave and add a date policy test.
- Keep current 09:00 Asia/Kolkata jobs and notification read/dedupe behavior; verify actual MySQL scheduler delivery in an approved test environment.
- Consider idempotency under multiple scheduler instances only if multi-instance deployment is in scope.
- **DB/dependency/security:** no dependency expected; existing bill and notification tables suffice. No real personal accounts/records should be used for verification.
- **Estimate:** 1–3 days plus owner-approved runtime verification. Scheduling and dedupe are **implemented**; overdue handling is partial.

### Phase 8.6 — Analytics and reporting

- Retain existing monthly/category charts, generic insights, and PDF/CSV exports.
- Add user-selected date filters or label each fixed period clearly; use consistent period boundaries.
- Align savings totals with the approved allocation definition from Phase 8.3.
- Add targeted no-data, rounding, date-range and CSV/PDF content tests; preserve CSV formula escaping.
- **DB/dependency/security:** no schema/dependency changes expected.
- **Estimate:** 1–2 days. Reports are **complete**; analytics needs limited consistency/filter work.

### Phase 8.7 — Final verification

- Run the existing Maven test suite, frontend lint and production build; review `git diff --check`.
- Add/run only focused tests for approved changes; verify owner scoping and financial totals with disposable H2 fixtures.
- With explicit owner approval and a safe disposable environment, verify MySQL schema compatibility and scheduler delivery. Do not use personal financial records.
- Check bill overdue/paid transitions, settlement concurrency, goal/split deletion policy, empty analytics/report output and browser UI loading/error/empty states.
- Update API and status documentation to match approved behavior; recheck dependency audit only if manifests change.
- **DB/dependency/security:** no additions expected unless the chosen custom-challenge schedule or cascade policy explicitly requires a migration. No credentials in reports or test output.
- **Estimate:** 1–2 days.

## 11. Features requiring no additional development

Subject to the documented live-verification caveats, no rebuild is warranted for:

- Occupation selection, static occupation recommendations, onboarding and profile editing.
- Multiple expected-income sources and optional source linkage on actual income transactions.
- Overall and category budgets, utilization display, same-scope overlap rejection and current warning threshold logic.
- Core savings goals, target dates, contribution history and progress display.
- Increasing/reverse/fixed challenge calculation and saved-entry tracking.
- Recurring bill creation, payment occurrence uniqueness, expense creation and recurrence advancement.
- Equal/custom split creation, sequential partial settlement records and outstanding balance calculation.
- Monthly income/expense trends, category chart, basic rule-based insight, and PDF/CSV transaction exports.
- Existing notification read/read-all, sequential deduplication and user ownership behavior.

These are already present in the backend/frontend/schema/API. Focus verification on the gaps above rather than reimplementing them.

## 12. Potential risks

- Incorrect savings period arithmetic can lead users to underspend or misread available cash; settle the definition before Phase 8.3.
- Deletion fixes must not silently erase linked transactions or settlement history. Use explicit semantics and tests.
- Concurrency fixes need to be tested against the actual persistence/locking model; sequential H2 tests alone do not prove MySQL race safety.
- Challenge-policy changes can alter existing user expectations; define `CUSTOM` and missed-day behavior before migration or UI changes.
- Reminder schedule execution and MySQL-specific constraints have not been verified live in this audit. Preserve the existing H2 evidence as implementation evidence, not production confirmation.
- No all-page browser matrix or frontend test suite is present in the reviewed repository. Add only targeted frontend verification for changed flows.
- Avoid introducing paid APIs, account connections, payment services, or unnecessary schema/dependency complexity.
- Preserve the unrelated untracked file `r`; it was not inspected or modified.

## 13. Additional expenditure estimate

**Direct additional expenditure: ₹0.** All recommended work uses the current project stack and existing local/test capabilities. No paid AI API, banking integration, payment gateway, subscription, or new dependency is recommended. Any future hosting or third-party verification cost is outside this audit and should not be assumed.

## 14. Final recommendation

Approve a narrow Phase 8 implementation beginning with the four high-priority correctness items: safe goal/split deletion, consistent savings-period arithmetic, concurrency-safe settlements, and visible overdue bills. Then implement only the owner-approved income variance/insight and challenge-policy improvements. Keep existing features intact, avoid new paid services and dependencies, and do not begin Phase 8.2 until the project owner approves this gap analysis and roadmap.

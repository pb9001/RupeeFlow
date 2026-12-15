# RupeeFlow — Phase 8.2: Financial Correctness and Data Integrity

**Baseline:** `6949f64` on `main`
**Scope:** Goal and split deletion integrity, split settlement concurrency, and consistent cash/savings calculations.
**Schema/dependencies:** No database schema changes or dependency additions.

## 1. Confirmed defects and root causes

- **Savings goal deletion:** Contribution rows referenced their parent goal, but deletion attempted to remove only the goal. The foreign key therefore prevented deletion. Goal completion was not consistently recalculated after target or contribution changes.
- **Split deletion:** Participant rows referenced the split and settlement rows referenced participants. Deleting only the split could fail on foreign keys. There was no safe policy for splits with existing settlement history.
- **Period/current balance mismatch:** Period income and expenses were combined with all-time savings contributions, mixing date ranges in available-cash figures. Some current-balance calculations could also include future-dated entries.
- **Settlement concurrency:** The existing settlement path already acquired a pessimistic write lock on the participant before reading settled amounts. That lock-and-read order was retained and covered by a concurrent regression test; it was not missing as the Phase 8.1 report had initially stated.

## 2. Implemented fixes

- Goal deletion now explicitly removes that goal's contribution rows and the goal within one transaction. Goal status is recalculated after target changes and contribution additions/removals: it is `COMPLETED` when contributions meet the target and otherwise `ACTIVE`. An existing `CANCELLED` status is preserved unless the caller explicitly changes it. There is no `PAUSED` goal status in the current model.
- Split deletion now locks participant rows in a stable order and checks for settlement history. It transactionally deletes participant and split-tracking rows only when no settlement exists. A split with settlement history returns HTTP 409. It never deletes reimbursement transactions or settlement history, and it leaves the original expense transaction untouched.
- Settlement retains `READ_COMMITTED` transaction boundaries and the participant `PESSIMISTIC_WRITE` lock; the outstanding amount is read after that lock. The concurrent regression asserts that competing payments cannot overpay and a rejected payment does not create reimbursement income.
- Dashboard, analytics, and allowance responses now distinguish period cash flow from current cumulative balances and expose explicit fields for each. Calculations use `BigDecimal` with two-decimal monetary precision and exclude future-dated entries from current balances.
- The UI confirmations describe the goal contribution-history/allocation effect and the split expense/settlement deletion policy. A split deletion conflict is shown to the user.
- `API.md` now documents the calculation definitions and deletion policies. Its Maven test count was updated to the verified result.

## 3. Financial calculation definitions

All current-balance date cutoffs use today in `Asia/Kolkata`.

| Metric | Definition |
|---|---|
| `periodIncome` | Actual income transactions within the inclusive selected date range. |
| `periodExpenses` | Actual expense transactions within the inclusive selected date range. |
| `periodNetCashFlow` | `periodIncome - periodExpenses`. Savings contributions are not expenses. |
| `periodSavingsContributions` | Goal contributions within the selected date range. |
| `currentCashBalance` | Cumulative actual income minus cumulative actual expenses through today. |
| `currentAllocatedSavings` | Goal contributions through today. |
| `currentAvailableCash` | `currentCashBalance - currentAllocatedSavings`; this may be negative. |
| Daily allowance | Available cash bounded by the applicable remaining budget, then divided by remaining days. The existing overall-budget precedence is retained; if no overall budget applies, eligible category balances are summed. |

Expected income is planning data and is never counted as cash. Challenge progress remains separate from actual savings allocations. Future-dated transactions and contributions are excluded from current balance calculations.

**Illustrative example (not user data):** If a selected period has ₹10,000 actual income and ₹4,000 expenses, its net cash flow is ₹6,000. If it also has ₹1,000 in goal contributions, `periodSavingsContributions` is ₹1,000; that amount is not subtracted again from period net cash flow. Current available cash instead uses cumulative actual transactions and cumulative contributions through today. Any expected-income forecast is excluded from both figures.

Dashboard defaults to the current month through today. Analytics overview uses a rolling 12-calendar-month window through today, and the current month in monthly analytics is capped at today. Allowance reports period contributions within its date window while its current balance fields remain cumulative through today.

## 4. Deletion policies

- **Savings goal:** Confirmation explains that contribution history will be removed and allocated savings released. The operation does not create, modify, or delete income/expense transactions. Ownership is checked before deletion.
- **Split without settlements:** Confirmation explains that split tracking and participant details will be removed, while the original expense remains recorded as an ordinary transaction. Ownership is checked before deletion.
- **Split with settlements:** Deletion is rejected with HTTP 409 and a clear UI message. Settlement history and linked reimbursement transactions are preserved.

## 5. Files changed

- Backend DTOs: `backend/src/main/java/com/rupeeflow/backend/dto/response/AdvancedDtos.java`, `backend/src/main/java/com/rupeeflow/backend/dto/response/CoreDtos.java`
- Backend repositories: `backend/src/main/java/com/rupeeflow/backend/repository/SavingsContributionRepository.java`, `SplitParticipantRepository.java`, `SplitSettlementRepository.java`, `TransactionRepository.java`
- Backend services: `backend/src/main/java/com/rupeeflow/backend/service/AdvancedFinancialService.java`, `AnalyticsAndReportService.java`, `CategoryAndTransactionService.java`
- Backend regression tests: `backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java`
- Frontend: `frontend/src/pages/user/allowance/AllowancePage.jsx`, `analytics/AnalyticsPage.jsx`, `dashboard/DashboardPage.jsx`, `savings/SavingsPage.jsx`, `splits/SplitsPage.jsx`, `frontend/src/services/dashboardApi.js`
- Documentation and QA assertion: `API.md`, `RupeeFlow Backend/QA Automation/03 Categories and Transactions/Dashboard Summary.request.yaml`, `PHASE_8_1_GAP_ANALYSIS.md`
- This report: `PHASE_8_2_PROGRESS.md`

The unrelated untracked file `r` was preserved. No application server was restarted, and no personal financial records were used.

## 6. Automated verification

- **Maven / Java 21:** 26 tests passed, with 0 failures, errors, or skips. This includes 21 backend QA tests, 1 application test, 3 JWT tests, and 1 token-hash test.
- **Concurrency regression:** H2-backed test concurrently attempts two ₹7 settlements against a ₹10 participant share; one succeeds and the other is rejected, with no reimbursement created for the rejected settlement. This is H2 evidence only, not proof of MySQL concurrency behavior.
- **Frontend lint:** Passed.
- **Frontend production build:** Passed.
- **`git diff --check`:** Passed before the progress report was added; a final check is recorded below after the report is written.
- **Focused browser UI verification:** Not completed. An isolated browser page was opened at `about:blank`, but the browser automation tool then could not resolve its returned page ID. The attempted UI test therefore did not navigate to the app or exercise any live data. The modified UI flows have build/lint coverage and backend disposable-fixture API coverage, but still need a successful mock-fixture browser run.

## 7. Expected versus actual calculations

Expected income is not treated as actual cash. Only actual income transactions affect `periodIncome` and `currentCashBalance`; only actual expense transactions affect `periodExpenses` and reduce current cash. Goal contributions affect the allocation metrics, not expenses or net cash flow. Contributions from another period do not reduce a selected period's net cash flow, but contributions through today are included in current allocated savings. Future-dated records affect neither current cash nor current allocations.

## 8. Concurrency results and remaining limitations

- H2 regression passed for the competing settlement case and confirms the failed overpayment attempt creates no reimbursement transaction.
- **MySQL concurrency verification remains pending.** No isolated MySQL environment was available for safe concurrency validation; H2 compatibility mode does not establish MySQL locking behavior.
- **Browser UI verification remains pending** because the browser page could not be controlled after opening. No live owner records were accessed.
- Analytics retains its documented rolling-window behavior; arbitrary user-selected analytics date filters were not added in this phase.

## 9. Database compatibility and risk

No schema or dependency changes were made. The implementation uses existing contribution, participant, settlement, transaction, and budget tables, with explicit transactional child-row removal for allowed deletions. The automated integration suite uses H2 in MySQL compatibility mode and the project retains its existing schema-validation approach. Production MySQL locking and concurrency semantics still require verification before claiming database-level concurrency assurance.

The split policy intentionally preserves the original expense even when split tracking is removed. Goal deletion intentionally releases allocations by removing contribution history. Users must review these effects in the confirmation copy before proceeding.

## 10. Final implementation verdict

The requested Phase 8.2 backend fixes, UI copy, API documentation, and regression coverage are implemented without schema changes, new dependencies, paid services, or personal-data access. Automated tests, lint, and production build pass. **Implementation is ready for review, with MySQL concurrency and mock-fixture browser UI verification explicitly pending; neither is represented as verified.**

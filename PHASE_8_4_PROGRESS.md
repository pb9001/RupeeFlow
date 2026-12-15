# RupeeFlow Phase 8.4 — Savings Goals and Challenges

## 1. Existing implementation assessment

Phase 8.2 already supported savings goals, goal contributions, ownership checks, transactional goal deletion, and goal completion recalculation. It did not expose target-date progress guidance.

Challenges already had increasing, reverse, fixed, and custom types, persisted daily planned/saved amounts, and owner-scoped routes. The existing custom calculation behaved like a fixed schedule, the reverse formula increased toward the start instead of decreasing by day, and challenge summaries did not explain schedule progress or missed days.

## 2. Confirmed gaps

- Custom schedules could not express selected saving days or rest days.
- Reverse schedules used the wrong daily formula and accepted negative end amounts.
- Challenge entry responses did not distinguish original scheduled dates from actual recording dates.
- Missed, partial, rest-day, and upcoming states were not derived.
- Challenge summaries omitted total planned savings, day counts, outstanding plan, and catch-up guidance.
- Completion/status updates and paused/cancelled state handling were insufficiently constrained.
- Goal responses lacked progress percentage, overdue information, and target-date contribution guidance.

## 3. Implemented improvements

- Added target-date progress, remaining/overdue days, and a suggested average daily contribution to goal responses. Suggestions are informational and never add contributions. Cancelled goals remain cancelled; contributions over target show zero remaining and capped 100% progress.
- Corrected increasing and reverse daily calculations; reverse schedules with any negative day are rejected. Fixed schedules retain one planned amount per day.
- Added selected-day custom schedules using the existing challenge-entry rows. Unlisted days are zero-plan rest days. Duplicate/out-of-duration days and custom totals that do not equal the target are rejected.
- Added editable 30-day increasing, reverse, and fixed templates, a selected-day ₹1,000 template, and a blank custom template.
- Added derived challenge day states, original `scheduledDate`, outstanding planned amounts, completed/missed counts, and non-mutating catch-up guidance.
- Challenge completion now depends on recorded savings meeting the configured target. Paused and cancelled challenges do not accrue missed days; terminal completed/cancelled states cannot be reopened through status updates. Positive savings cannot be recorded on a rest day.
- Challenge progress does not create transactions or savings-goal contributions and remains outside actual cash and allocated-savings calculations.
- Improved the savings and challenge pages with INR summaries, goal-date guidance, editable day-wise custom schedules, schedule/state details, duplicate-submission guards, destructive confirmations, and responsive/theme-aware presentation.

## 4. Challenge calculation formulas

- Increasing: `dayAmount = baseAmount + stepAmount × (dayNumber - 1)`.
- Reverse: `dayAmount = baseAmount - stepAmount × (dayNumber - 1)`.
- Fixed: `dayAmount = baseAmount`.
- Custom: use the amount configured for that day; omitted days are zero.
- Duration is limited to 1–365 days. Monetary inputs allow at most two decimal places. Reverse schedules that become negative are rejected.
- A custom schedule must have at least one entry, a positive total equal to the challenge target, unique day numbers from 1 through duration, and non-negative planned amounts.
- Summary progress is recorded savings divided by target, capped at 100%; target remaining is never negative. Total planned and total recorded amounts are reported separately.

## 5. Custom schedule validation rules

The request accepts `customSchedule: [{dayNumber, plannedAmount}]` only for `CUSTOM`. Duplicate days, day numbers outside the challenge duration, negative or over-precision values, a zero total, and a total that does not equal `targetAmount` are rejected. Existing custom challenge entry amounts are read as stored and are not rewritten or reinterpreted.

The frontend computes custom totals in integer cents and submits the actual selected-day schedule. Unselected days remain rest days. Templates are editable before submission.

## 6. Missed-day and catch-up policies

Scheduled dates are derived from the challenge start date and day number. The existing `savingDate` field continues to represent the actual date of a recorded saving; it is reset to the scheduled date when the record is cleared.

- Positive-plan days derive as upcoming, due today, partially saved, completed, missed, or inactive according to schedule date, saved amount, and challenge status.
- Zero-plan days are rest days and are never missed; positive savings are rejected for them.
- Past partial or missing planned amounts contribute to outstanding planned savings. Suggested catch-up is the past outstanding amount divided by remaining future positive-plan days, rounded up to paise. It is guidance only and does not change any planned amount.
- Recording a day updates its saved total, rather than appending an entry. The UI explains this so partial or catch-up totals can be corrected without creating fake history.
- Paused, cancelled, and completed challenges do not accrue missed days. The schema has no pause history, so after resume it cannot distinguish days missed during a pause from other past unsaved days.

## 7. Completion and status policies

Recorded savings reaching the configured target completes an active challenge; elapsed time alone does not. A challenge can be explicitly marked complete only after its recorded total reaches target. Paused challenges can resume, cancelled challenges cannot resume, and completed challenges cannot be paused or cancelled. Deleting a recorded entry recalculates completion for non-paused/non-cancelled challenges.

Goal completion continues to be recalculated after target changes and contribution changes, with cancelled status preserved. Goal progress guidance does not create savings contributions.

## 8. Financial calculation consistency

Challenge entries are separate habit-tracking records, not actual financial transactions or savings-goal allocations. H2 regression coverage confirms challenge entries do not change dashboard current cash, allocated savings, or available cash. Goal contributions remain the supported allocation operation. No income or expense transaction is created or modified by challenge progress.

All backend monetary calculations use `BigDecimal` at two-decimal precision. Frontend custom schedule sums use integer cents.

## 9. Files modified

- `backend/src/main/java/com/rupeeflow/backend/controller/AdvancedFinancialController.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/request/AdvancedDtos.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/response/AdvancedDtos.java`
- `backend/src/main/java/com/rupeeflow/backend/enums/ChallengeEntryState.java` (new)
- `backend/src/main/java/com/rupeeflow/backend/service/AdvancedFinancialService.java`
- `backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java`
- `frontend/src/pages/user/challenges/ChallengesPage.jsx`
- `frontend/src/pages/user/savings/SavingsPage.jsx`
- `frontend/src/services/advancedApi.js`
- `frontend/src/styles/finance-pages.css`
- `API.md`
- `PHASE_8_4_PROGRESS.md` (this report)

No schema, dependency, authentication, or unrelated project changes were introduced for this phase. The unrelated untracked file `r` and earlier phase reports were preserved.

## 10. Automated test results

Java 21 Maven tests using the repository's H2 MySQL-mode test database: **31 passed, 0 failures, 0 errors, 0 skipped**.

Added regression coverage for increasing/reverse/fixed/custom totals, negative reverse schedules, duplicate/out-of-range/mismatched custom schedules, rest days, missed and partial states, catch-up guidance, completion, paused/cancelled behavior, goal date calculations, over-target contributions, ownership isolation, and separation from actual cash/allocation totals.

Frontend ESLint: **passed**. Frontend production build: **passed**. `git diff --check`: **passed**; Git printed only existing line-ending conversion notices.

H2 evidence is not MySQL verification. No isolated MySQL verification was performed; MySQL remains pending for Phase 9.

## 11. Browser verification results

Used the integrated browser against the existing frontend server and intercepted API calls with disposable mock responses. No browser request wrote to the backend or used account/financial records.

Verified:

- Goal target, progress, remaining amount, days remaining, and suggested average display from the supplied fixture.
- Custom schedule template selection, adding a selected day, changing its amount, and recalculating the total to ₹250.00.
- The custom challenge POST body carried the selected schedule and matching target; the request was fulfilled by the mock only.
- Challenge details displayed partial saving, rest-day and upcoming states, original due dates, outstanding planned amounts, and challenge/cash separation.
- Light and dark theme toggles remained available; savings and challenge dialogs remained visible at a 390 × 844 mobile viewport.

These are mocked UI checks, not live API or MySQL checks.

## 12. Remaining limitations

- The current schema stores one saved total per challenge day, not append-only contribution history; repeated entry updates overwrite that day's saved total.
- Pause start/end history is not stored, so missed days after resuming cannot be attributed precisely to the active or paused period.
- Catch-up is advisory and does not reschedule or redistribute planned amounts.
- Existing custom challenges retain their stored planned amounts; there is no migration or silent reinterpretation.
- No isolated MySQL environment was used. MySQL concurrency and deployment database behavior remain unverified for Phase 9.

## 13. Additional expenditure

₹0. No new dependencies or paid services.

## 14. Final implementation verdict

Phase 8.4 implementation and targeted verification are complete. Backend H2 regressions, frontend lint/build, and isolated mock-browser checks passed. No database schema change was needed. Review may proceed; actual MySQL verification remains explicitly pending for Phase 9.

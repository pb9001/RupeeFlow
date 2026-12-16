# RupeeFlow Phase 9.2 — Real MySQL Concurrency and Data Integrity

## Phase 9.2 closure | 15 December 2026

**Phase 9.2 is officially closed. Phase 9.3 is ready to begin and remains unstarted.**

| Post-fix real MySQL run | Passed | Evidence |
|---|---:|---|
| Initial full suite | 15/15 | Surefire reviewed at the initial verification checkpoint |
| Stability run 1 | 15/15 | Owner confirmation |
| Stability run 2 | 15/15 | Owner confirmation |
| Stability run 3 | 15/15 | Owner confirmation |
| **Total** | **60/60** | **Four complete runs of the same 15 cases** |

At closure, the latest retained Surefire XML contained 15 passing invocations. Its companion text summary recorded zero failures, errors or skips and 11.55 seconds elapsed. Surefire reuses these report paths. The three repeat results above are attributed to the owner, and only the latest retained report was inspected during closure. The pre-fix run (13/15) is excluded from the post-fix total.

| Verification | Actual result |
|---|---|
| Default offline backend suite | BUILD SUCCESS, 38 tests, zero failures, errors or skips |
| MySQL suite compilation | Offline test compilation passed |
| Frontend lint and production build | Both passed |
| Production dependency audit | Zero vulnerabilities reported |
| Git whitespace checks | Passed |
| Latest available MySQL Surefire result | 15 passed, 0 failures, 0 errors, 0 skipped, 11.55 seconds |
| Phase 9.2 financial scenarios and teardown | All passed, including normal teardown and the simulated-failure cleanup regression. |

The suite exercises competing and valid settlements, both split deletion orderings, duplicate bill payments, history and month-end recurrence, rollback after flushed writes, savings lifecycle and ownership, and financial reconciliation including report exports. The ordered split test now waits for the competing transaction to execute its identity query before releasing the first transaction. A new regression exercises teardown after a simulated failure following a committed bill payment and checks the fixture user, bill, payment and ledger rows are gone. The prior integrity run verified normal teardown for its own fixture. The full run passed cleanupAfterFixtureFailure and reported no teardown errors. Evidence comes from the test lifecycle and its assertions.

**Concurrent contributions.** Both independent contributions committed and the database sum reached 10.02 for a 10.00 target, but the returned goal status stayed ACTIVE. Each writer could calculate status before seeing the other contribution. Existing-goal mutations now lock the owner-scoped goal before modifying it and use READ_COMMITTED so the aggregate includes commits made while waiting for the lock.

**Settlement before deletion.** The participant lock serialized writes, but the subsequent ordinary history lookup could use the deleting transaction's earlier snapshot. Surefire logged a foreign-key rejection and the caller received DataIntegrityViolationException. Deletion now uses a locking read for the first settlement after locking participants, so newly committed history is visible to the domain conflict check. The original exception and status assertions are retained for regression coverage.

**Post-fix regressions.** Concurrent contributions produced 10.02, COMPLETED and 100% progress. Settlement-first deletion returned DuplicateResourceException and preserved the participant, settlement and ledger history. Delete-first also passed.

**Isolation and cleanup.** Setup checked the database and dedicated localhost account, 18 InnoDB tables, 24 foreign keys and 16 default categories. Each registration tracked a previously unused email. Transactional teardown rechecked identity, locked each tracked user, removed its dependent rows, and asserted zero users remained with that email. The simulated failure case independently checked the fixture bill, payment, transactions and user after teardown. Evidence is scoped to these fixtures and assertions.

**Worktree review.** Ownership filters remain on locking queries. The test profile uses environment references for secrets. A targeted scan across modified and untracked files found no matching private keys, provider tokens or literal test-secret assignments. The pre-existing unrelated untracked file `r` was left untouched.

The isolated database, dedicated account, direct JDBC preflight, identity guard, schema validation, disabled scheduler and random loopback port remain in use. Additional expenditure was INR 0.

**Connector/J support.** Vendor support for Connector/J 26.10.0 with MySQL 8.0.46 remains an open maintenance question. The owner resolved the earlier authentication failure by correcting the environment password. Dependencies remain unchanged.

<details>
<summary>Historical checkpoints and audit findings (superseded by the status above)</summary>

## Owner execution and JDBC diagnosis, 15 December 2026

Two owner runs each reported 14 errors in 14 tests during context initialization. The latest Surefire XML shows the mysql-test profile active, Hikari starting, and MySQL rejecting the dedicated account with error 1045, SQLState 28000, using password YES. Hibernate then failed to determine the dialect. The report does not establish which password bytes reached Connector/J or why MySQL rejected authentication. No scenario reached fixture setup. All financial results and cleanup verification remain pending.

The integration suite now checks the environment bindings in the Surefire JVM and attempts a read-only direct JDBC identity query before Hibernate startup. The updated test class compiled offline. The next owner run can identify an absent variable, binding mismatch or JDBC error code separately. The original application startup guard and schema validation remain enabled.


## Current verification checkpoint, 15 December 2026

The owner imported `rupeeflow_test_schema.sql` and verified 18 tables, 24 foreign keys and 16 default categories. The owner confirmed that `SELECT DATABASE()` returned `rupeeflow_test`, that `CURRENT_USER()` returned `rupeeflow_test_user@localhost`, and that the account has SELECT, INSERT, UPDATE and DELETE on the test schema only. Provisioning is complete.

Codex checked process-variable presence only. Both test secrets are available in the owner's PowerShell according to the owner and absent in Codex. Codex reran the default Maven suite (38 passed, zero failures, errors or skips), frontend lint and production build (passed), production dependency audit (zero vulnerabilities), and Git whitespace checks (passed).

The new explicitly selected `Phase9MySqlIT` suite compiled. Its checks cover competing settlements, split deletion racing settlement, bill payments, savings and ownership, flushed transaction rollback, reconciliation, database integrity and transactional fixture cleanup. Each test verifies the database and account before creating any fixtures. The test application uses a temporary loopback port. Live Spring startup, MySQL scenario outcomes and post-run cleanup await the owner's execution. Codex ran zero MySQL scenarios and created zero MySQL fixtures. No financial defect has yet been confirmed by this suite.

Run from the owner's already configured PowerShell:

```powershell
Set-Location -LiteralPath 'E:\RupeeFlow\backend'
.\mvnw.cmd -o '-Dtest=Phase9MySqlIT' test
```

The final readiness verdict is pending the MySQL test result. Earlier audit entries below describe the state before owner provisioning.


**Date:** 2026-12-15
**Status:** **BLOCKED — no Phase 9.2 MySQL test was run.**

## Safety gate

The local MySQL TCP port is reachable, but no dedicated `rupeeflow_test` database or test credential was configured. No MySQL authentication, SQL query, database creation, fixture write, or destructive operation was attempted. The normal `rupeeflow` database was not accessed. There are no Phase 9.2 MySQL results to report.

A fail-closed `mysql-test` profile is available. It hardcodes the dedicated database and username, requires secrets from environment variables, validates the schema without modifying it, binds to loopback port 8081, disables scheduled jobs, and refuses startup unless `SELECT DATABASE()` returns exactly `rupeeflow_test`. Its runtime connection guard is unit-tested but has not been exercised against a real MySQL server.

Owner/administrator provisioning instructions are in `PHASE_9_1_PROGRESS.md`. Phase 9.2 can proceed only after the owner approves provisioning and the profile passes its live startup/database-identity check.

## Requested MySQL scenarios

| Scenario | Real MySQL execution | Result |
|---|---:|---|
| Concurrent ₹7/₹7 settlements against ₹10 outstanding, repeated; one success, one rejection, ₹7 settled/₹3 outstanding | 0 | **Blocked** |
| Valid concurrent settlements within outstanding amount | 0 | **Blocked** |
| Rejected request leaves no partial reimbursement/financial records; no overpayment; balances reconcile | 0 | **Blocked** |
| Concurrent split deletion vs. settlement, both operation orderings, ownership/history/orphan checks | 0 | **Blocked** |
| Concurrent payment requests for one recurring-bill occurrence; one payment/expense/date advance | 0 | **Blocked** |
| Inactive, invalid, stale bill payment; month-end recurrence; deactivation history preservation | 0 | **Blocked** |
| Genuine rollback after intermediate writes for settlement, bill payment, goal deletion, split deletion | 0 | **Blocked** |
| Savings contribution accumulation, target/status recalculation, over-target totals, cancellation, deletion, concurrency | 0 | **Blocked** |
| API-to-database financial reconciliation and two-decimal precision | 0 | **Blocked** |
| Foreign keys, orphans, duplicates, ownership, allocations, and invalid monetary values in isolated DB | 0 | **Blocked** |

The current H2 suite passed but is not MySQL evidence. In particular, existing invalid-occurrence and duplicate-payment tests do not establish rollback after an intermediate database write. Existing H2 split-settlement concurrency does not establish InnoDB lock behavior. The prior reports' scheduler method invocations do not establish scheduled MySQL delivery.

## Fixes, cleanup, and counts

- Reproducible MySQL defects discovered: **none; testing was blocked before execution**.
- MySQL fixes or schema changes: **none**.
- MySQL test executions: **0**.
- MySQL fixture records created: **0**; cleanup was not applicable.
- Existing production records modified/deleted: **0**.
- Backend automated suite after adding test-safety configuration: **38 passed; 0 failures, 0 errors, 0 skipped**. This includes two unit tests of the database-name guard and uses no MySQL.
- No additional dependencies, paid services, or expenditure.

**Phase 9.2 is not complete.** Do not treat H2 or mocked-browser evidence as satisfying these checks. Phase 9.3 was not started.

</details>

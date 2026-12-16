# RupeeFlow — Combined Phase 9.1 and 9.2 Verification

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

## Phase 9.1 closure | 15 December 2026

**Phase 9.1 is complete and closed. The Phase 9.2 closure above records subsequent work.**

The owner confirmed that `DB_TEST_PASSWORD` contained an incorrect password. Configuring it with the existing generated test account password restored both MySQL CLI authentication using the environment credential and the direct JDBC preflight. The resolution required no password reset, dependency change, database modification or relaxation of security controls.

From `backend`, the owner ran `./mvnw.cmd -o '-Dtest=Phase9MySqlIT#databaseIntegrity' test` and reported **BUILD SUCCESS**. At Phase 9.1 closure, the Surefire XML identified the sole case as `databaseIntegrity`. The companion text report recorded **1 test, 0 failures, 0 errors, 0 skipped, 8.261 s**. Subsequent runs reuse the report paths under `backend/target/surefire-reports/` for `com.rupeeflow.backend.Phase9MySqlIT`.

Before registering a fixture, the passing setup asserted the database was `rupeeflow_test`, the authenticated account was the dedicated localhost test account, and the schema contained 18 InnoDB tables, 24 foreign keys and 16 default categories. The owner previously verified DML-only grants on that schema. The integrity case checked foreign-key enforcement, scanned all 24 relationships for orphans and passed its transaction, bill and split consistency checks.

Setup verified the generated fixture email was unused before registration. Transactional teardown rechecked the database and account, locked the matching user, removed dependent rows scoped to its ID, asserted one matching user deletion, and asserted zero remaining users with that email. The passing lifecycle supplies the cleanup evidence for this run.

**Connector/J support consideration.** Surefire identifies Connector/J 26.10.0 and MySQL 8.0.46. Confirm vendor support for that pairing separately during dependency maintenance. Authentication succeeded with the installed driver after the environment password was corrected.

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
**Project:** `E:\RupeeFlow`
**Branch / baseline:** `main` / `9bffbcd244edb0c2c27e88fa055c864f47049259`
**Additional expenditure:** ₹0

## 1. Executive summary

The baseline audit completed and passed. A dedicated, fail-closed MySQL test profile was added without adding dependencies or changing the schema. The profile targets only `rupeeflow_test`, checks the actual database name before accepting requests, and disables test-profile scheduled jobs.

**The required isolated MySQL environment could not be provisioned or authenticated in this execution. No MySQL statement or database write was made. Consequently, every mandatory Phase 9.2 MySQL scenario is blocked, and neither Phase 9.1 nor Phase 9.2 may be marked complete.** Owner/administrator approval and credentials are required before continuing.

## 2. Baseline verification

| Check | Actual result |
|---|---|
| Git branch / commit | `main` / `9bffbcd244edb0c2c27e88fa055c864f47049259` |
| Remote `origin/main` | `9bffbcd244edb0c2c27e88fa055c864f47049259`; matches local `main` |
| Initial worktree | Only `?? r`; that unrelated file was not opened, changed, or removed |
| Java | 21.0.13.1 (Microsoft OpenJDK) |
| Maven Wrapper | Maven 3.10.2 |
| Baseline Maven suite | **36 tests; 0 failures, 0 errors, 0 skipped; BUILD SUCCESS** |
| Frontend lint | **Passed** (`npm run lint`) |
| Frontend production build | **Passed** (`npm run build`, Vite 8.4.2) |
| Production dependency audit | **0 vulnerabilities** (`npm audit --omit=dev`, from `frontend`) |
| `git diff --check` | Passed at baseline and after changes |
| Backend health | Existing `http://localhost:8080/api/health` returned HTTP 200; server not restarted |
| Frontend availability | Existing `http://localhost:5173` returned HTTP 200; server not restarted |
| MySQL TCP | `localhost:3306` accepted TCP; no MySQL login or SQL query was made |
| Candidate test port | `127.0.0.1:8081` was not accepting connections at probe time |
| MySQL/schema compatibility | **Blocked**; server identity/version and actual database schema were not authenticated or queried |

Java and Maven configuration match the project requirement. Dependency checks used existing manifests/lockfile; nothing was upgraded. The working tree at completion contains only this task's intended files plus the unchanged untracked `r`.

## 3. Isolated environment and safety evidence

Added `backend/src/main/resources/application-mysql-test.properties`:

- Fixed JDBC target: `jdbc:mysql://localhost:3306/rupeeflow_test`.
- Dedicated user: `rupeeflow_test_user`.
- Password and JWT secret are required from `DB_TEST_PASSWORD` and `JWT_TEST_SECRET`; no secret values are stored in Git.
- Hibernate uses `ddl-auto=validate`; SQL logging is disabled.
- Binds the separate app instance to `127.0.0.1:8081`.
- Disables scheduled jobs in the test profile; normal scheduling remains enabled unless explicitly disabled.

Added `MySqlTestDatabaseGuard`, active only for profile `mysql-test`. During application initialization it issues read-only `SELECT DATABASE()` and aborts unless the result is exactly `rupeeflow_test`. Two unit tests cover acceptance of that database and rejection of `rupeeflow`. These tests use a mocked `JdbcTemplate`; **they do not prove a live MySQL connection or live guard execution**.

The schema file declares 18 InnoDB tables and 24 foreign-key declarations. It remains unchanged. The profile and schema were not run against MySQL. No scheduler, test server, or additional database process was started. No normal `rupeeflow` database connection or write was attempted.

### Minimum owner/administrator provisioning

The following is provided for owner review only; **it was not executed**. Use an administrative MySQL session, generate the password locally, and keep it out of chat and source control:

```sql
CREATE DATABASE rupeeflow_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'rupeeflow_test_user'@'localhost' IDENTIFIED BY '<owner-generated unique password>';
GRANT SELECT, INSERT, UPDATE, DELETE ON rupeeflow_test.* TO 'rupeeflow_test_user'@'localhost';
```

Apply the approved initial schema only to that newly created, empty test database. The schema contains `USE rupeeflow;`; this PowerShell command substitutes the database name in memory and leaves the repository file unchanged:

```powershell
$env:MYSQL_ADMIN_USER = '<local MySQL administrator username>'
$schema = [System.IO.File]::ReadAllText('.\rupeeflow_schema.sql')
$schema = $schema.Replace('USE rupeeflow;', 'USE rupeeflow_test;')
$schema | mysql --host=localhost --user=$env:MYSQL_ADMIN_USER --password
```

The application test account receives DML-only access; the administrator applies the schema. The DDL auto-commits, so do not rerun against a non-empty database. After private environment variables are set, launch only the separate profile, for example from `backend`:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'mysql-test'
.\mvnw.cmd spring-boot:run
```

The startup guard must succeed before fixture writes. If provisioning or access fails, stop and resolve it with the owner; do not fall back to `rupeeflow`, H2, or embedded databases for MySQL evidence.

## 4. Existing coverage and previously completed tests

- Current backend automated coverage includes **31 H2-backed API/integration tests**, one application-context test, three JWT tests, and one token-hash test. H2 uses MySQL mode; it is not MySQL/InnoDB evidence.
- The H2 coverage includes authentication and ownership checks, a concurrent split-settlement case, split deletion/history behavior, recurring bill payments and duplicate occurrences, month-end recurrence, goal/contribution behavior, scheduler methods called directly, and financial analytics/report reconciliation.
- Previous reports document a 410/410 Postman assertion aggregate across successful MySQL folder runs. It is historical and was not rerun. This checkout had zero files in `postman/collections`; it has 160 `.request.yaml` request definitions under `RupeeFlow Backend`.
- Previous mocked browser evidence includes 12 Phase 8.2 scenarios, 13 Phase 8.5 scenarios, and 23 Phase 8.6 scenarios. Their API calls used in-memory fixtures; they are not live persistence or CORS evidence.
- The backend status report documents an intermittent first-run authentication sanity-check failure that passes on rerun; its cause remains unknown.

## 5. Requested concurrency and integrity results

**Real MySQL test executions: 0. All cases below are BLOCKED, not passed or failed.**

| Area | Real MySQL result |
|---|---|
| ₹7/₹7 competing settlements against ₹10; repeatability; valid concurrent settlements | **Blocked** |
| Exactly one reimbursement, ₹7 settled/₹3 outstanding, no rejected-request partial writes, no overpayment, reconciled balances | **Blocked** |
| Settlement racing split deletion, both operation orderings, settlement-history preservation, original expense preservation, no orphans | **Blocked** |
| Same-occurrence recurring bill payment race, exactly one transaction/payment/date advance, duplicate rejection | **Blocked** |
| Inactive/invalid/stale bill handling, month-end recurrence, deactivation history | **Blocked** |
| Genuine rollback after an intermediate write for settlements, bill payments, goal deletion, and split deletion | **Blocked** |
| Goal contributions, target changes, over-target saved totals, capped progress, cancellation, deletion/reallocation, concurrent updates | **Blocked** |
| Independent API/database financial calculations, cash and allocation reconciliation, reporting measures, two-decimal precision | **Blocked** |
| Foreign keys/orphans, duplicate occurrences/reimbursements, overpayments, invalid amounts, cross-user ownership, allocation and relationship consistency | **Blocked** |

Existing H2 tests provide useful regression coverage only. Validation rejection before a write is not evidence of transaction rollback after a write. No production failure switch or endpoint was introduced.

## 6. Scheduler, security, and performance inventory

- **Schedulers:** H2 tests invoke scheduler methods directly and verify schedule annotations/deduplication. Actual timed delivery against MySQL remains outstanding. The new MySQL-test profile disables scheduled jobs to keep tests isolated.
- **Security:** Existing tests cover authentication/session lifecycle, role restrictions, expired/revoked sessions, concurrent refresh rotation, browser cookie/origin policy, recovery, JWTs, and token hashing. Live MySQL ownership checks, production-like CORS/cookie behavior, and a separate adversarial security assessment remain outstanding.
- **Reporting:** Existing H2 report tests reconcile CSV/PDF contents and selected-period totals. Real MySQL/API-to-database reconciliation remains outstanding.
- **Performance:** No load or benchmark test was run. After MySQL approval, define an owner-approved synthetic data volume and throughput target, measure request latency percentiles and error rates under concurrency, inspect connection/lock waits and query plans, and verify accounting invariants. No paid load-testing service is required.

## 7. Automated validation and fixes

| Validation | Baseline | After test-safety changes |
|---|---:|---:|
| Maven tests | 36 passed; 0 failures/errors/skips | **38 passed; 0 failures/errors/skips** |
| Frontend lint | Passed | Not rerun; frontend unchanged |
| Frontend production build | Passed | Not rerun; frontend unchanged |
| `npm audit --omit=dev` | 0 vulnerabilities | Not rerun; manifests/lockfile unchanged |
| `git diff --check` | Passed | Passed |

The two added tests verify only the database-name guard logic using a mock. No reproducible MySQL defect was found because MySQL cases could not run. No financial fix, schema change, or dependency change was made.

## 8. Fixtures, credential scan, and cleanup

- Test fixtures created in MySQL: **0**. Cleanup verification: not applicable; no DB writes occurred.
- Normal database records modified or deleted: **0**.
- Existing owner servers restarted/stopped: **0**.
- Credential handling: no credentials were requested, read from processes, printed, or committed. The newly added profile contains environment-variable references only.
- A targeted scan of task-added configuration and reports found no private-key blocks, provider-token patterns, or literal test credentials. This is not a full repository secrets audit.
- `r` remains unmodified and untracked.

## 9. Files changed

- `backend/src/main/java/com/rupeeflow/backend/config/SchedulingConfig.java`
- `backend/src/main/java/com/rupeeflow/backend/config/MySqlTestDatabaseGuard.java`
- `backend/src/main/resources/application-mysql-test.properties`
- `backend/src/test/java/com/rupeeflow/backend/config/MySqlTestDatabaseGuardTests.java`
- `PHASE_9_1_PROGRESS.md`
- `PHASE_9_2_PROGRESS.md`
- `PHASE_9_1_2_VERIFICATION.md`

No dependency manifests/lockfiles or schema files changed. No files were staged, committed, or pushed. Phase 9.3 was not started.

## 10. Final readiness verdict

- **Passed:** baseline repository/runtime checks, initial automated suite, frontend lint/build/audit, post-change 38-test backend suite, fail-closed guard unit tests, and diff whitespace check.
- **Blocked:** actual test DB provisioning/authentication, live schema validation, and all mandatory real MySQL Phase 9.2 tests.
- **Failed:** none observed.
- **Deferred:** live MySQL concurrency/rollback/reconciliation/integrity, timed scheduler behavior, production-like CORS/cookies, and performance testing.
- **H2 evidence:** automated tests only; not promoted to MySQL evidence.
- **Real MySQL evidence:** TCP port reachable only; **zero database queries and zero test writes**.

**Combined Phase 9.1/9.2 is not ready for completion or owner acceptance as finished.** Owner/administrator approval and private test credentials are the blocker. Phase 9.2 must not be marked complete until the mandatory MySQL scenarios run successfully.

</details>

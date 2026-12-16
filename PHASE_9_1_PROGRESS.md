# RupeeFlow Phase 9.1 — Testing Environment and Baseline Audit

## Phase 9.1 closure | 15 December 2026

**Phase 9.1 is complete and closed. Phase 9.2 subsequently closed with 60/60 post-fix MySQL executions. Phase 9.3 is ready and unstarted. See [the final verification report](PHASE_9_1_2_VERIFICATION.md).**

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
**Branch / baseline:** `main` / `9bffbcd244edb0c2c27e88fa055c864f47049259`

## Status

The repository, runtime, application availability, and automated baseline were verified. A fail-closed MySQL test profile was added. **Phase 9.1 remains blocked** because an authenticated, separately provisioned MySQL test database is not yet available. No database was selected or written to.

## Baseline results

| Check | Result |
|---|---|
| Current branch and commit | `main`, `9bffbcd244edb0c2c27e88fa055c864f47049259` |
| Local vs. remote `main` | Match; `origin/main` resolves to the same commit |
| Initial working tree | Only the unrelated untracked `r`; it was left untouched |
| Java / Maven | Java 21.0.13.1; Maven Wrapper 3.10.2 |
| Initial backend suite | **36 passed; 0 failures, 0 errors, 0 skipped** |
| Frontend lint / build | Passed / passed |
| `npm audit --omit=dev` | **0 vulnerabilities** |
| `git diff --check` | Passed before and after the code change |
| Backend health / frontend | Existing endpoints returned HTTP 200; neither server was restarted |
| MySQL TCP port | `localhost:3306` accepted a TCP connection; no database login/query was attempted |
| Test port candidate | `127.0.0.1:8081` was not accepting connections at check time |
| Schema | Reviewed approved schema: 18 InnoDB tables and 24 foreign-key declarations; no schema changes |
| Credentials / authenticated DB compatibility | **Not verified**; no test DB credentials were configured |

The MySQL port probe is not proof of MySQL authentication, database existence, server version, schema compatibility, or safe write permissions. The backend health response also does not establish that the isolated test database is usable.

## Existing test inventory

- Current automated tests use H2 in MySQL mode, not MySQL.
- The 31-test backend integration suite covers authentication/authorization, transactions and dashboard calculations, savings goals/contributions, split creation/settlement/deletion, recurring bills/payment history, scheduler methods invoked directly, analytics, CSV/PDF reports, and ownership checks. Existing coverage includes a concurrent split-settlement test and sequential bill occurrence/duplicate and month-end cases.
- The completed Phase 8 suite also includes JWT and token-hash tests. Previous reports document H2 results only.
- `BACKEND_STATUS.md` records 410/410 Postman assertions aggregated from prior successful folder runs against MySQL. This is historical evidence, not rerun here. No files were present under `postman/collections` during this audit; 160 individual `.request.yaml` definitions were found under `RupeeFlow Backend`.
- Previous reports document mocked browser runs, including 12 Phase 8.2 scenarios, 13 Phase 8.5 scenarios, and 23 Phase 8.6 scenarios. Mocked API responses do not verify persistence, CORS, or MySQL behavior.
- Outstanding: all requested MySQL concurrency, rollback-after-write, database-integrity, financial-reconciliation, and MySQL savings/contribution checks; actual scheduled delivery; production-like CORS/cookie validation; and performance/load testing.

## Isolated MySQL profile added

`backend/src/main/resources/application-mysql-test.properties` targets only `rupeeflow_test`, uses the dedicated `rupeeflow_test_user`, binds to loopback port 8081, requires `DB_TEST_PASSWORD` and `JWT_TEST_SECRET` from the process environment, and uses `ddl-auto=validate`. It disables scheduling for this profile. `MySqlTestDatabaseGuard` executes read-only `SELECT DATABASE()` during startup and refuses any database name other than `rupeeflow_test`. Normal profile scheduling remains enabled by default.

The guard and scheduler-default behavior compile and pass the backend suite, but the profile has **not** been started against MySQL. Actual DB identity and schema compatibility are therefore still unverified.

## Owner-approved provisioning required

No commands below were executed. An owner/DB administrator must approve and run the following against the local MySQL server. Generate a unique password locally and do not send it in chat or commit it.

In an administrative MySQL session:

```sql
CREATE DATABASE rupeeflow_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'rupeeflow_test_user'@'localhost' IDENTIFIED BY '<owner-generated unique password>';
GRANT SELECT, INSERT, UPDATE, DELETE ON rupeeflow_test.* TO 'rupeeflow_test_user'@'localhost';
```

Apply the approved schema to the newly created, empty test database only, using an administrative account. This substitutes the schema's `USE rupeeflow;` in memory and does not edit the checked-in schema file:

```powershell
$env:MYSQL_ADMIN_USER = '<local MySQL administrator username>'
$schema = [System.IO.File]::ReadAllText('.\rupeeflow_schema.sql')
$schema = $schema.Replace('USE rupeeflow;', 'USE rupeeflow_test;')
$schema | mysql --host=localhost --user=$env:MYSQL_ADMIN_USER --password
```

Do not rerun the schema on a non-empty database; its DDL auto-commits. The application account receives DML only, not schema-altering privileges. After provisioning, the test secrets must be set privately as `DB_TEST_PASSWORD` and `JWT_TEST_SECRET`; then the `mysql-test` profile must start successfully and pass its database-name guard before any API fixture writes.

## Files changed for Phase 9.1

- `backend/src/main/resources/application-mysql-test.properties`
- `backend/src/main/java/com/rupeeflow/backend/config/MySqlTestDatabaseGuard.java`
- `backend/src/main/java/com/rupeeflow/backend/config/SchedulingConfig.java`
- `backend/src/test/java/com/rupeeflow/backend/config/MySqlTestDatabaseGuardTests.java`

No database, schema, dependency, production endpoint, or owner server was changed. Additional expenditure: **₹0**.

**Phase 9.1 verdict: baseline audit passed; isolated MySQL provisioning and actual DB verification are blocked pending owner/administrator approval.**

</details>

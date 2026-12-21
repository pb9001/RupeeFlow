# Phase 12.3 integration failure resolved

The complete integration-only workflow passed on 2026-12-18 at 23:08 IST. Run `59b68e43-7420-4197-9183-60b2d6ba9cb1` completed with 52 H2 tests and 19 MySQL tests, zero failures, errors or skips, and successful removal of its disposable instance. No owner rerun is required for this verification milestone.

## Exact failure in run 6aa545b6-5c92-4755-b974-73ec175b798c

The failing stage was MySQL integration test application-context startup, not authorization, MySQL startup, schema import or migration.

`DualAccountMySqlConcurrencyIT` (3 errors) and `Phase123MigrationMySqlIT` (1 error) used `WebEnvironment.NONE`. The application still imported `SecurityConfig`, whose `authenticationManager` bean needs `AuthenticationConfiguration`. Servlet security auto-configuration was unavailable in that non-web context. Surefire recorded `UnsatisfiedDependencyException`, caused by `NoSuchBeanDefinitionException` for `org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration`.

The same run passed all 52 H2 tests and all 15 `Phase9MySqlIT` tests. Those results, timestamps and the original exception classification were saved before rerunning in `backend/target/phase123-diagnostics/6aa545b6-5c92-4755-b974-73ec175b798c-recovered.txt`.

The retained directory is `C:\Users\HP\AppData\Local\Temp\RupeeFlow-Phase123-6aa545b6-5c92-4755-b974-73ec175b798c`, with datadir `data`, recorded server PID 3088 and port 52972. Its log shows readiness, SQL SHUTDOWN and normal shutdown completion at 2026-12-18 17:30:25 UTC. Its PID is absent and port vacant. It was inspected without restarting, altering or deleting it.

## Why diagnostics hid the failure

1. `Find-TestSuite` accessed `.Value` directly on a regex MatchCollection. Under PowerShell StrictMode an empty collection throws `PropertyNotFoundStrict`. Reproduced against the original Surefire files. Even the successful Phase9 suite triggered this, so parsing stopped before test totals and Spring causes were reported.
2. The parser recognized only missing-table/column errors, not missing Spring beans. Maven output was discarded without a sanitized failure classification.
3. The outer catch discarded the actionable exception and printed only a generic message; cleanup and report-writing catches similarly hid details.
4. The diagnostics directory was populated only by migration failures. Integration-only execution therefore produced no diagnostic journal. The summary was written only after cleanup and its interactive prompt, making it vulnerable to interruption during cleanup.

At inspection time there was no integration-only or GUID summary for this run. `phase123-mysql-verification-report.txt` still correctly contained the successful migration checks from run `8fd10806...`. The retained evidence cannot establish whether the missing final integration summary resulted from interruption during cleanup or a report-write error; the old implementation recorded neither. No unsupported historical explanation is claimed.

## Corrections

- Both affected suites now use `WebEnvironment.MOCK`, providing servlet security infrastructure without starting another HTTP listener or weakening application security.
- Empty regex matches are safely enumerated in both Surefire parsing and startup-log parsing.
- Named stages and sanitized results are printed and appended immediately to a per-run journal. Missing bean classes, exception classes, failed test names, SQLSTATE/vendor codes and selected Maven failure categories are reported without dumping credentials, SQL, environment values or raw Maven/Spring output.
- Unexpected errors include stage, exception class, allowlisted error ID and script line. PowerShell can put an entire thrown message into its error ID, so arbitrary IDs are withheld. Synthetic-secret regression tests verify this.
- Reports are saved before cleanup with `CLEANUP PENDING`, then finalized afterward. Report-write failures display safe metadata and the journal location; unique per-run reports remain separate from the mode-specific summary. The successful migration report is preserved.

## Additional defects exposed by full execution

The first validation run, `1ff13d4a-3c8a-438f-b462-2ed6c51b8bf7`, successfully exercised the new diagnostics and cleanup and exposed two failures previously masked by Spring startup:

- **Connection exhaustion:** three distinct Spring contexts cached Hikari pools, exhausting the disposable server's unchanged 20-connection limit. Phase9 preflight failed with SQLSTATE 08004 / MySQL 1040. Each MySQL suite now uses `DirtiesContext(AFTER_CLASS)` to close its context and pool before the next suite. No primary or disposable server connection-limit reconfiguration was needed.
- **Stale password reads:** two concurrency tests allowed both operations to accept the same candidate password. `changePassword` loaded a User before waiting for the email lock, establishing a MySQL REPEATABLE READ snapshot and caching the entity. A later non-locking counterpart read could still see the pre-commit password despite the serialization lock. The lock-identity lookup now returns only the normalized email; password-bearing actor and counterpart reads use current pessimistic locking reads. Registration and reset-password checks use the same current-read approach. Existing tests now pass without weakening their assertions.

## Validation evidence

Final full run: `59b68e43-7420-4197-9183-60b2d6ba9cb1`, disposable loopback port 53516, process exit code 0.

| Suite | Tests | Failures | Errors | Skips |
|---|---:|---:|---:|---:|
| H2 regression | 52 | 0 | 0 | 0 |
| Phase9MySqlIT | 15 | 0 | 0 | 0 |
| DualAccountMySqlConcurrencyIT | 3 | 0 | 0 | 0 |
| Phase123MigrationMySqlIT | 1 | 0 | 0 | 0 |

This exercised prerequisite checks, fresh datadir initialization, dynamic-port startup, exact SQL/datadir/UUID identity checks, synthetic schema and restricted account creation, schema metadata checks, H2 and MySQL execution, Surefire parsing, verified SQL shutdown, authorized deletion, and final report writing. The validation harness supplied the exact existing authorization tokens only for its newly created disposable runs. Normal scripts retain their interactive authorization prompts and identity/deletion guards.

The final report is `backend/target/phase123-integration-verification-report.txt`; immutable-by-convention evidence is also in `backend/target/phase123-59b68e43-7420-4197-9183-60b2d6ba9cb1.txt` and the corresponding diagnostic journal. Both validation instances were removed. No migration SQL or migration fixtures were rerun; `Phase123MigrationMySqlIT` checks the fresh integration schema and does not execute migration DDL.

Helper regression scripts passed. Coverage includes selected-port transport, missing/3306 port rejection, Windows argument quoting, PID/listener shutdown guards, empty/multiple diagnostic matches, passing/failing/missing/stale reports, missing Spring beans, secret-safe unexpected exceptions, incremental journals, pre-cleanup/final report writing and report-write failure preservation. All PowerShell files parse. The pre-cleanup checkpoint and report-write failure paths added after the full run were exercised separately by the diagnostic regression script.

Focused `git diff --check` passed for changed tracked code. The repository-wide check still identifies the pre-existing EOF blank line in `UserAndProfileService.java`, which was not changed in this investigation.

## Preservation and remaining state

Read-only final checks show `MySQL80` still Running with service PID 5308; its listeners remain PID 5864 on ports 3306 and 33060. No personal database, existing service or retained datadir was modified. No credentials were printed. No commits, pushes or deployments occurred.

SHA256 values remain unchanged:

- `r`: `2D77F19C3AB7C748E764B5E094D289F565DE58C1994C7B17725574F51A165C8A`
- Original migration report: `B3117D74C1F1BBE739619ED5037D1118893AD9BF5FE5010D71163F33ED26CC2A`

There are no remaining blockers to the integration verification milestone and no owner rerun is requested. The failed run's stopped datadir remains as evidence; deleting it would be a separate explicitly authorized cleanup, not a verification prerequisite.

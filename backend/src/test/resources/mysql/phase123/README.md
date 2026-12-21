# Phase 12.3 isolated MySQL migration verification

## One-command Windows workflow

### Final integration milestone (migration already passed)

Completed on 2026-12-18: run `59b68e43-7420-4197-9183-60b2d6ba9cb1` passed all 52 H2 and 19 MySQL tests and cleaned up its disposable instance. See `backend/scripts/PHASE123-INTEGRATION-RESOLUTION.md` for the failure investigation and evidence. No owner rerun is needed for that milestone. Future runs print stage diagnostics, journal them under `target/phase123-diagnostics/<run-id>.txt`, and save results before the cleanup prompt as well as afterward.

```powershell
E:\RupeeFlow\backend\scripts\verify-phase123-mysql.ps1 -IntegrationOnly
```

This mode never connects to the existing port 3306 server. After confirmation it creates a fresh temporary MySQL instance on an ephemeral loopback port, imports `rupeeflow_test_schema.sql`, and creates a new restricted `rupeeflow_test_user@localhost` with SELECT/INSERT/UPDATE/DELETE on that disposable schema only. Its random password is delivered through stdin and child environment variables, never command-line arguments or credential files. The new account's authentication verifier exists only inside the disposable MySQL data directory.

The Java guards accept only localhost, `rupeeflow_test`, the designated restricted account, a port in 49152..65535, and an exact match to the workflow's confirmed temporary data directory. They retain Hibernate validation and grant checks. This mode reruns the 52 H2 tests because test Java changed, then requires exactly 19 MySQL tests with zero failures/errors/skips. It skips all migration fixtures and migration SQL. Results go to `backend/target/phase123-integration-verification-report.txt` and a unique per-run report; the successful migration report is preserved. No service switch or edits to Java/SQL are needed.

Three reviewed retained runs used ports 52278, 52469 and 49984. Read-only inspection now confirms their recorded PIDs are absent and these ports have no listeners. To stop and remove those reviewed runs only:

```powershell
E:\RupeeFlow\backend\scripts\cleanup-phase123-retained.ps1
```

This separate cleanup checks live server identity, requests explicit confirmation for each run, uses SQL SHUTDOWN, checks listener closure, rejects reparse points, and validates the exact temp parent and run directory before deletion. It never stops the installed MySQL service. For already-stopped instances, it validates the reviewed run path, startup port/PID records, on-disk UUID, PID-file consistency, PID absence and port vacancy. Ambiguous identity fails closed. Use `-InspectOnly` for read-only validation. Deletion still requires the exact per-run confirmation.

The workflow now validates the disposable legacy migration first. It then checks the existing integration schema for the lock table, NOT NULL `email_normalized`, composite uniqueness, and absence of legacy email-only uniqueness before starting Maven. It never repairs the existing `rupeeflow_test` automatically.

### Primary-service independence

Use `-IntegrationOnly` for the final milestone. No service switch, primary-server credentials, or port 3306 connection is required. The authentication-only and default workflows intentionally target the existing restricted test schema; they are not prerequisites for integration-only verification.

For a failed connection, first run the read-only authentication check:

```powershell
E:\RupeeFlow\backend\scripts\verify-phase123-mysql.ps1 -AuthenticationOnly
```

Enter the test-account password at the hidden prompt. This checks identity and grants and exits before Maven or database writes. Share only the sanitized numeric MySQL error and its explanation from the report. Error 1045 can mean an incorrect password or an account/host mismatch; it does not establish that a reset is necessary. No password reset or grant changes are automated.

If the same error persists, independently check the native client using its hidden password prompt:

```powershell
mysql --no-defaults --protocol=TCP --host=127.0.0.1 --port=3306 --user=rupeeflow_test_user --database=rupeeflow_test --password --execute="SELECT DATABASE(),CURRENT_USER();"
```

Do not include a password in the command or share raw diagnostic output. A successful native check and failed script check would isolate credential transport/client configuration for further investigation. A matching failure requires reviewing the reported MySQL error before considering any owner-approved account reset.

From PowerShell, run:

```powershell
Set-Location E:\RupeeFlow
.\backend\scripts\verify-phase123-mysql.ps1
```

The script verifies Java 21, MySQL client/server 8.0.46, and the exact existing `localhost:3306/rupeeflow_test` identity and schema-scoped grants. It securely prompts for the restricted test-account password, creates a temporary JWT test secret in memory, and runs `Phase9MySqlIT`, `DualAccountMySqlConcurrencyIT`, and `Phase123MigrationMySqlIT` only after a typed confirmation. It reads their Surefire XML to record actual class and total counts.

If `mysqld.exe` 8.0.46 is available beside the client, the script asks for another explicit confirmation, creates a fresh MySQL data directory beneath the Windows temp directory, binds that server only to loopback on a dynamically selected port, and uses the existing synthetic legacy fixtures to test successful migration and preflight rejection. It checks the server's exact temp data directory before every migration operation. The temporary server uses a local-only disposable instance and no stored password. The script never uses Docker or falls back to another existing database. If the server binary is missing or its version differs, the workflow stops before integration tests.

At the end, the script stops its own temporary server and asks for a distinct typed confirmation before deleting only its GUID-named temp directory. Declining cleanup leaves the stopped synthetic data directory for review. The report is written to `backend/target/phase123-mysql-verification-report.txt` and excludes passwords, JWT secrets, and raw Maven/MySQL output. An interrupted Windows session may prevent cleanup; in that case the server PID and its temp directory should be checked before removing anything.

These scripts do not connect migration DDL to an application database. They create only synthetic accounts, synthetic financial rows, and synthetic refresh-session records. Never point the migration procedure at `rupeeflow`, `rupeeflow_test`, a personal database, or a hosted database.

## Manual procedure

Use a local disposable MySQL 8.0+ instance with no unrelated or valuable schemas and a disposable operator account. MySQL schema-creation privileges are server-scoped, so do not use a shared, personal, or production server for these commands. If either dedicated schema name already exists, stop and investigate; do not reuse or overwrite it. For this exercise, there should be no valuable data in either schema.

From a PowerShell terminal with the MySQL client installed:

```powershell
mysql --host=127.0.0.1 --port=3306 --user=<disposable-schema-operator> --password --execute="SOURCE E:/RupeeFlow/backend/src/test/resources/mysql/phase123/01_create_disposable_legacy_database.sql"
```

The client prompts for the password. Confirm the script output names exactly `rupeeflow_phase123_migration_test` and synthetic IDs 910001/910002 and 920001/920002. Then run the migration as a separate invocation. `SOURCE` executes the versioned migration with its DELIMITER procedure guards; never use the mysql `--force` option, because any guard or DDL failure must stop the script:

```powershell
mysql --host=127.0.0.1 --port=3306 --user=<disposable-schema-operator> --password --database=rupeeflow_phase123_migration_test --execute="SOURCE E:/RupeeFlow/backend/src/main/resources/db/migration/V12_3_email_role_identity.sql"
```

Only if the migration exits successfully, run the post-migration assertions:

```powershell
mysql --host=127.0.0.1 --port=3306 --user=<disposable-schema-operator> --password --database=rupeeflow_phase123_migration_test --execute="SOURCE E:/RupeeFlow/backend/src/test/resources/mysql/phase123/02_verify_migrated_database.sql"
```

The assertions check the pre-existing IDs and `transactions.user_id` ownership, normalized-email backfill, revocation of pre-cutover refresh sessions, USER and ADMIN sharing a normalized email, and rejection of another same-role identity. A successful migration plus these assertions is execution evidence; the existing `Phase123MigrationMySqlIT` checks the separate `rupeeflow_test` schema and does not execute migration DDL.

To exercise a stopping preflight, create the second disposable schema:

```powershell
mysql --host=127.0.0.1 --port=3306 --user=<disposable-schema-operator> --password --execute="SOURCE E:/RupeeFlow/backend/src/test/resources/mysql/phase123/03_create_preflight_failure_database.sql"
```

Then source the migration with `--database=rupeeflow_phase123_preflight_fail`. It must stop at the normalized duplicate preflight before adding `email_normalized`. Verify this without changing the schema:

```powershell
mysql --host=127.0.0.1 --port=3306 --user=<disposable-schema-operator> --password --database=rupeeflow_phase123_preflight_fail --execute="SOURCE E:/RupeeFlow/backend/src/main/resources/db/migration/V12_3_email_role_identity.sql"
mysql --host=127.0.0.1 --port=3306 --user=<disposable-schema-operator> --password --database=rupeeflow_phase123_preflight_fail --execute="SELECT DATABASE(), COUNT(*) AS normalized_column_count FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='email_normalized'; SELECT COUNT(*) AS legacy_email_unique_index_rows FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND index_name='old_email_unique' AND non_unique=0;"
```

Expected values are the failure schema name, `normalized_column_count=0`, and one legacy-index row. The failed call leaves the named preflight stored procedure behind because MySQL commits procedure DDL; inspect and drop that helper manually before dropping only this disposable schema.

MySQL DDL implicitly commits. A failed run may leave some DDL applied even though a stored-procedure guard stops subsequent statements. Do not blindly rerun the migration. Capture the error and schema state, then either restore a verified pre-migration backup or reconcile the partial DDL manually. The cutover step revokes all active refresh sessions; legacy access JWTs fail the new subject/uid/session checks, and refresh-session revocation prevents them being exchanged for new tokens. For a live rollout, stop application traffic during schema migration and restart only after validation; users must sign in again. A logical rollback after same-email identities have been added is unsafe until duplicate normalized emails across roles are removed or resolved, and schema-only rollback will not restore revoked sessions. Once verification is complete, preserve logs and drop only the disposable `rupeeflow_phase123_migration_test` schema after confirming its exact name and local server target.

The disposable scripts intentionally do not include valid password hashes, production identities, production tokens, or real financial data.


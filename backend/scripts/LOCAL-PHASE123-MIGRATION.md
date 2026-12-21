# Local rupeeflow migration: owner workflow

Prepared 2026-12-19. **Not executed against any database.** Offline wrapper safety tests pass. The verified migration SQL, backend code, Hibernate `validate`, production and `rupeeflow_test` are unchanged. Existing successful regression/migration tests were not repeated.

## Minimum owner commands

For the interrupted identity failure, run only the read-only check first:

```powershell
E:\RupeeFlow\backend\scripts\migrate-local-phase123.ps1 -IdentityOnly
```

Enter `CHECK-LOCAL-IDENTITY` and the password at the hidden prompt. This mode exits after identity verification, before backup, restore or migration. Sanitized failure diagnostics are retained in `backend/target/phase123-local-diagnostics`; share only the `STOPPED:` line if it fails, never credentials or raw MySQL output.

Stop every local backend instance, scheduled job and other writer. Use a private PowerShell terminal with access to the installed MySQL process and datadir (elevated if Windows denies inspection). Existing MySQL 8.0.46 tools must be on PATH. The script uses the local `root@localhost` administrative account; its password is prompted invisibly, never passed in arguments or written to a credentials file. No grants are changed on the installed server.

```powershell
E:\RupeeFlow\backend\scripts\migrate-local-phase123.ps1
```

After the initial `CHECK-LOCAL-IDENTITY` read-only approval, two further exact, case-sensitive confirmations are required:

1. `PREPARE-LOCAL-<displayed-server-UUID>` confirms that the independently checked datadir/UUID is the **local development** instance, not production, all writers are stopped, and backup/isolated restore preparation is authorized.
2. `MIGRATE-LOCAL-RUPEEFLOW-<displayed-server-UUID>` approves the actual migration **only after backup restoration and comparison pass**. Decline or close the prompt to leave the original schema unchanged. Neither token has a command-line bypass.

Compare the displayed datadir with the installed MySQL service configuration and UUID with that directory's `auto.cnf`. A loopback address alone is not proof that a database is development. Do not approve a server shared with production workloads. The script additionally verifies the local listener executable, SQL/on-disk UUID, version, port and authenticated account. It has no configurable host/schema and never falls back to a remote endpoint or test database.

After the script reports PASS, start the existing backend using your existing local credentials/JWT environment. Explicitly pin the local JDBC target and retain Hibernate validation:

```powershell
cd E:\RupeeFlow\backend
.\mvnw.cmd -DskipTests spring-boot:run "-Dspring-boot.run.arguments=--spring.profiles.active=local --spring.datasource.url=jdbc:mysql://localhost:3306/rupeeflow --spring.jpa.hibernate.ddl-auto=validate"
```

Successful startup completes the full Hibernate mapping compatibility check. This does not run regression tests. All users must sign in again. If validation still fails, keep the backend stopped and inspect the specific schema discrepancy; never switch to `update`, `create` or `create-drop`.

## What the wrapper does

- Reuses the reviewed process-launch, Windows argument quoting and hidden-password conversion helpers from `verify-phase123-mysql.ps1` without executing its test workflow. Executes the existing `V12_3_email_role_identity.sql` unchanged, with a pinned SHA256 and no `--force` error continuation.
- Pins the installed target to TCP `127.0.0.1:3306/rupeeflow`, disables client defaults/login paths, checks local/on-disk server identity, and rejects active app connections, port 8080, replication/read-only configuration, unexpected table sets/engines, cross-schema foreign keys, triggers/routines/events, partial migrations, bad emails/roles, duplicate normalized identities and incorrect legacy uniqueness. Writers on other ports or intermittent clients must also remain stopped by the owner.
- Creates a private, current-Windows-user-only directory under `%LOCALAPPDATA%\RupeeFlow-LocalMigration-<GUID>`. Keeps the full single-schema SQL backup, SHA256, report and restored data there, outside Git and outside Maven `target` (so `mvn clean` cannot delete the backup). Treat all of it as sensitive. The dump includes original tables, records, IDs, indexes and constraints; preflight refuses unsupported stored objects rather than omitting them silently.
- Restores the backup to a **new separate MySQL process/datadir** on an ephemeral loopback port, with a random password, MySQL X/binlog/events disabled. Compares deterministic full-row fingerprints of every original table, including IDs, password hashes, ownership and financial values. Rechecks that the original data did not change. This verifies the actual backup; it does not rerun regression suites or migrate the rehearsal database.
- Displays the final migration approval prompt, then rechecks server identity, quietness, preflight, unchanged source records and backup/migration hashes before applying SQL. The installed server receives no schema/data writes until this approval. The temporary server receives only the explicitly approved backup restoration.
- Verifies the normalized column/type/nullability/backfill, exact composite uniqueness, removed email-only uniqueness, InnoDB lock table/key/timestamp, revoked sessions, and preserved original rows. Only `users.updated_at` and `refresh_tokens.revoked_at` are excluded from final old-column comparison because the verified SQL intentionally affects them. Backup/restore comparison includes those fields. Accounts, original email/password fields, IDs and financial fields must remain identical.
- Stops only its own rehearsal process and retains backup/evidence. It never deletes any database or datadir, stops the installed service, changes configuration, resets installed-server credentials, or runs Maven/tests.

## Failure and recovery

MySQL DDL auto-commits. A failure after `MIGRATION STARTED` can leave a partial migration. **Do not rerun the SQL or wrapper blindly**, and do not import the fresh-install `rupeeflow_schema.sql` over existing data. Keep all writers stopped and retain the private backup/report. The wrapper rejects an existing normalized column/lock table and leftover stored procedures on subsequent attempts.

Full rollback requires a separately reviewed and explicitly approved restoration of the verified backup to the exact local target. No destructive rollback is automated. Restoring only schema DDL does not restore revoked refresh sessions. This workflow cannot undo writes made by other clients; maintenance-mode discipline is required throughout.

An interrupted host/session can leave the rehearsal process alive. Its PID, port and unique datadir are journaled in the private report. Verify those identities before stopping it; never stop the installed MySQL service. Its random credential initialization file may remain if startup was interrupted; keep the entire directory private. Backup/rehearsal cleanup is a separate owner action after acceptance and retention decisions.

## Preparation verification and remaining gate

Identity-fix checkpoint: the interrupted changes already frame the SQL identity row, enumerate regex matches explicitly under StrictMode, reject missing/duplicate rows, decode the hex datadir, and journal stage/identity-step/error metadata while withholding raw failures. `test-local-phase123-identity.ps1` now verifies those changes offline, including warnings mixed into the launcher's combined stdout/stderr and malformed responses. It passed on Windows PowerShell. No original local identity failure journal was available at resumption, so the exact historical exception remains unconfirmed; successful CLI authentication alone does not establish that parsing, datadir access or listener/process inspection succeeds. The owner-only identity check above is the remaining live verification step. Existing backup, restore comparison and final migration approval guards are preserved.

`powershell.exe -NoProfile -File backend/scripts/test-local-phase123-safety.ps1` passed offline: exact approval/rejection, pinned endpoint and clone port rejection, credential/output redaction, preflight failures, compatibility guard, row-comparison projections, active-backend rejection and identity-mismatch rejection. No MySQL connections, live backups/restores, or migration execution were performed during preparation. Live execution and full Hibernate startup verification remain gated on the owner's command and approvals above. No commits, pushes or deployments.

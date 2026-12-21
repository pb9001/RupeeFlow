# Phase 12.3 cleanup and integration review

## Finding

The cleanup was NOT selecting 3306. Invoke-DisposableMySql passes --protocol=TCP --host=127.0.0.1 --port=$MySqlPort. Get-SafeMySqlFailure incorrectly described every error 2003 as a 3306 failure. The retained instances are now stopped; requiring a successful SQL identity query for stopped instances caused cleanup to abort. The diagnostic now identifies the selected disposable endpoint without suggesting a primary-service change.

## Read-only machine evidence

MySQL80: Running, service PID 5308. MySQL listeners: PID 5864 on :: port 3306 and 33060. Process command lines were unavailable to the inspection account, so no primary datadir is inferred. No service changes or primary SQL connections were made.

All retained datadirs are below C:\Users\HP\AppData\Local\Temp. Recorded PIDs come from matching startup logs and retained PID files; they are not currently running.

| Run ID | Port | Recorded PID | Datadir relative to temp | Current state |
|---|---:|---:|---|---|
| 0f69d0fb-5821-4f64-96fe-966f8ac528d6 | 52278 | 14616 | RupeeFlow-Phase123-0f69d0fb-5821-4f64-96fe-966f8ac528d6\data | PID absent, port vacant |
| 44ddd803-c7ad-4c5f-a0dd-55fe017b2cf4 | 52469 | 13636 | RupeeFlow-Phase123-44ddd803-c7ad-4c5f-a0dd-55fe017b2cf4\data | PID absent, port vacant |
| 8fd10806-db96-4d32-9aea-fb24bdd3afcb | 49984 | 8904 | RupeeFlow-Phase123-8fd10806-db96-4d32-9aea-fb24bdd3afcb\data | PID absent, port vacant |

## Corrections and review

- Cleanup remains restricted to the three reviewed run IDs. Exact temp parent/name, no reparse points, version/port/PID startup records, on-disk UUID and PID-file consistency are checked before requesting deletion authorization.
- Live cleanup additionally requires the recorded mysqld PID to own the exact loopback listener, and SQL identity must match version 8.0.46, selected port, exact datadir and on-disk UUID. Only that instance receives SQL SHUTDOWN.
- Stopped cleanup does not require SQL authentication or primary-service availability. Recorded PID absence and OS port vacancy must both be established. Permission failures or ambiguous identities retain files. Cleanup repeats guards after the confirmation prompt. One blocked run does not prevent inspection of the others; any failure returns nonzero.
- Verification cleanup now handles an exited child, waits for actual process exit after SHUTDOWN, and checks OS listeners. An arbitrary SQL error no longer counts as proof of shutdown.
- Disposable clients reject missing/out-of-range ports, including 3306. Integration-only SQL and Maven calls recheck disposable identity. All three Java suites already use RF_TEST_PORT with their guarded RF_TEST_DATADIR. Integration-only bypasses the primary authentication branch and creates its own restricted account. Other modes clear inherited RF_TEST_PORT/RF_TEST_DATADIR before Maven. Conflicting mode switches are rejected.
- Child stdout/stderr are drained before writing SQL stdin, avoiding pipe deadlock. Windows argument quoting now preserves trailing backslashes. Missing Surefire suites are collected as an array, avoiding StrictMode scalar Count failures.
- Integration and authentication reports use separate filenames; each run also gets a GUID report. The prior successful positive and negative migration evidence remains untouched. Removed obsolete README instructions requiring a service switch.

## Validation

PowerShell parsing passed for all three scripts. test-phase123-helpers.ps1 passed: real client connection to stopped port 52278, correct sanitized diagnostic, missing/3306 port rejection, real Windows child argument round-trip, and occupied-port/existing-PID/stopped-state guards. cleanup-phase123-retained.ps1 -InspectOnly passed on all three actual retained directories without any shutdown or deletion.

The integration-only control flow, SQL setup, Java URL/datadir guards, Maven environment transport and report handling were reviewed. The full integration run has NOT been rerun; its 52 H2 and 19 MySQL tests remain the final milestone. This review does not claim those tests passed. Repository-wide git diff --check reports an existing blank line at EOF in UserAndProfileService.java, outside these edits.

No personal database, service, migration SQL, or untracked r was changed. Nothing was committed, pushed or deployed. Retained instance directories remain pending explicit deletion authorization.

Preserved SHA256:
- backend/target/phase123-mysql-verification-report.txt: B3117D74C1F1BBE739619ED5037D1118893AD9BF5FE5010D71163F33ED26CC2A
- r: 2D77F19C3AB7C748E764B5E094D289F565DE58C1994C7B17725574F51A165C8A

## Minimum finish commands

Run in the normal owner PowerShell session, which can read OS listener information:

```powershell
& E:\RupeeFlow\backend\scripts\cleanup-phase123-retained.ps1
& E:\RupeeFlow\backend\scripts\verify-phase123-mysql.ps1 -IntegrationOnly
```

Enter the exact confirmation tokens printed by each script. Retained cleanup requires REMOVE-<full-run-ID>; integration uses RUN-PHASE123-MYSQL, CREATE-PHASE123-<new-run-tag>, and REMOVE-PHASE123-<new-run-tag>. These are write/deletion authorization prompts, not troubleshooting steps. No primary MySQL password or service operation is required. The final integration report is backend/target/phase123-integration-verification-report.txt. Completion requires 52 H2 and 19 MySQL tests with zero failures/errors/skips and authorized cleanup.

[CmdletBinding()]
param(
    [switch]$IdentityOnly,
    [switch]$BackupRestoreOnly,
    [string]$ExpectedServerUuid='74ae5a11-76ee-11f1-8034-246a0e1df9ba',
    [string]$ExpectedDataDirectory='C:\ProgramData\MySQL\MySQL Server 8.0\Data'
)

# Interactive owner workflow. Never invoked by application startup or tests.
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'local-phase123-mysql.ps1')
$Migration = Join-Path $BackendRoot 'src/main/resources/db/migration/V12_3_email_role_identity.sql'
$MigrationHash = 'D1F41D1A30A0C4EAED7123358990E5B9087A21A4F7CF941D9BC279E8CDF265DC'
function Note([string]$Message) {
    Write-Host $Message
    foreach ($destination in @($script:DiagnosticPath,$script:Report)) {
        if ($destination) {
            try { Add-Content -LiteralPath $destination -Value $Message -Encoding UTF8 }
            catch { Write-Warning ('Diagnostic write failed: ' + (Get-SafeWorkflowError $_)) }
        }
    }
}
function Set-LocalStage([string]$Name) { $script:Stage=$Name; Note "STAGE: $Name" }
function Hash-Text([string]$Value) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try { ([BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($Value)))).Replace('-','') }
    finally { $sha.Dispose() }
}
function Assert-Legacy {
    $schema = Get-Content -LiteralPath (Join-Path (Split-Path $BackendRoot -Parent) 'rupeeflow_schema.sql') -Raw
    $expectedTables = @([regex]::Matches($schema,'(?im)^CREATE TABLE ([a-z_]+)') | ForEach-Object { $_.Groups[1].Value } | Where-Object { $_ -ne 'email_operation_locks' } | Sort-Object)
    $actualTables = @((Invoke-Sql "SELECT table_name FROM information_schema.tables WHERE table_schema=DATABASE() ORDER BY table_name;") -split "`r?`n")
    Require ($expectedTables.Count -gt 0 -and ($expectedTables -join '|') -ceq ($actualTables -join '|')) 'Legacy table set differs from the application schema; inspect before migration.'
    $checks = [ordered]@{
        'wrong selected schema' = "SELECT DATABASE()<>'rupeeflow';"
        'replication configured' = 'SELECT (SELECT COUNT(*) FROM performance_schema.replication_connection_configuration)+(SELECT COUNT(*) FROM performance_schema.replication_group_members);'
        'read-only server' = 'SELECT @@read_only OR @@super_read_only;'
        'unexpected non-InnoDB tables/views' = "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND (table_type<>'BASE TABLE' OR engine<>'InnoDB');"
        'triggers, routines or events require separate review' = "SELECT (SELECT COUNT(*) FROM information_schema.triggers WHERE trigger_schema=DATABASE())+(SELECT COUNT(*) FROM information_schema.routines WHERE routine_schema=DATABASE())+(SELECT COUNT(*) FROM information_schema.events WHERE event_schema=DATABASE());"
        'cross-schema foreign keys require review' = "SELECT COUNT(*) FROM information_schema.key_column_usage WHERE referenced_table_schema IS NOT NULL AND ((table_schema=DATABASE() AND referenced_table_schema<>DATABASE()) OR (referenced_table_schema=DATABASE() AND table_schema<>DATABASE()));"
        'partial/already applied migration' = "SELECT (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='email_normalized')+(SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='email_operation_locks');"
        'missing legacy session column' = "SELECT COUNT(*)<>1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='refresh_tokens' AND column_name='revoked_at';"
        'blank or non-ASCII email' = "SELECT COUNT(*) FROM users WHERE email IS NULL OR TRIM(email)='' OR email REGEXP '[^ -~]';"
        'invalid account role' = "SELECT COUNT(*) FROM users WHERE role IS NULL OR role NOT IN ('USER','ADMIN');"
        'duplicate normalized email/role' = 'SELECT COUNT(*) FROM (SELECT LOWER(TRIM(email)),role FROM users GROUP BY LOWER(TRIM(email)),role HAVING COUNT(*)>1) d;'
        'legacy unique email index mismatch' = "SELECT COUNT(*)<>1 FROM (SELECT index_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' GROUP BY index_name HAVING COUNT(*)=1 AND MAX(non_unique)=0 AND MAX(column_name)='email') d;"
    }
    foreach ($entry in $checks.GetEnumerator()) { Require ((Invoke-Sql $entry.Value) -ceq '0') ("Preflight rejected: " + $entry.Key) }
}
function Get-RowSnapshot([switch]$Clone, [switch]$AfterMigration) {
    $snapshot = [ordered]@{}
    foreach ($table in $script:Columns.Keys) {
        $columns = @($script:Columns[$table])
        # Only these fields are intentionally modified by the verified SQL.
        if ($AfterMigration -and $table -eq 'users') { $columns = @($columns | Where-Object { $_ -ne 'updated_at' }) }
        if ($AfterMigration -and $table -eq 'refresh_tokens') { $columns = @($columns | Where-Object { $_ -ne 'revoked_at' }) }
        $quoted = ($columns | ForEach-Object { '`' + $_ + '`' }) -join ','
        $rows = Invoke-Sql ("SELECT SHA2(CAST(JSON_ARRAY($quoted) AS CHAR),256) AS digest FROM ``$table`` ORDER BY digest;") -Clone:$Clone
        $snapshot[$table] = Hash-Text $rows
    }
    $snapshot | ConvertTo-Json -Compress
}
function Get-ProtectedAccountSnapshot([switch]$Clone) {
    $parts = @()
    foreach ($table in $script:Columns.Keys) {
        if ($script:Columns[$table] -contains 'user_id') {
            $columns = ($script:Columns[$table] | ForEach-Object { '`' + $_ + '`' }) -join ','
            $parts += (Invoke-Sql "SELECT '$table',SHA2(CAST(JSON_ARRAY($columns) AS CHAR),256) FROM ``$table`` WHERE user_id IN (6,31,37) ORDER BY id;" -Clone:$Clone)
        }
    }
    return Hash-Text ($parts -join "`n")
}
function Assert-Compatible {
    $sql = @'
SELECT
 (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='email_normalized' AND data_type='varchar' AND character_maximum_length=255 AND is_nullable='NO')=1
 AND (SELECT COUNT(*) FROM (SELECT index_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='email_normalized,role' AND SUM(sub_part IS NOT NULL)=0) x)=1
 AND (SELECT COUNT(*) FROM (SELECT index_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='email') x)=0
 AND (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='email_operation_locks' AND engine='InnoDB')=1
 AND (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='email_operation_locks' AND ((column_name='email_normalized' AND data_type='varchar' AND character_maximum_length=255 AND is_nullable='NO' AND column_key='PRI') OR (column_name='created_at' AND data_type='datetime' AND datetime_precision=6 AND is_nullable='NO')))=2
 AND (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='email_operation_locks' AND index_name='PRIMARY')=1
 AND NOT EXISTS(SELECT 1 FROM users WHERE email_normalized IS NULL OR email_normalized='' OR BINARY email_normalized<>BINARY LOWER(TRIM(email)))
 AND NOT EXISTS(SELECT 1 FROM users GROUP BY email_normalized,role HAVING COUNT(*)>1)
 AND NOT EXISTS(SELECT 1 FROM refresh_tokens WHERE revoked_at IS NULL);
'@
    Require ((Invoke-Sql $sql) -ceq '1') 'Postflight schema/session validation failed; keep backend stopped.'
}
function Assert-CurrentPhase123 {
    $required = @('users','email_operation_locks','financial_profiles','transactions','refresh_tokens','password_reset_tokens')
    foreach ($table in $required) {
        Require ((Invoke-Sql "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='$table' AND table_type='BASE TABLE';") -ceq '1') "Current Phase 12.3 schema is missing required table: $table."
    }
    # Backup-only validation must not require all refresh sessions to be revoked.
    # That is a migration postcondition; active sessions are data that this mode preserves.
    $checks = @(
        @('normalized email column', "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='email_normalized' AND data_type='varchar' AND character_maximum_length=255 AND is_nullable='NO';", '1'),
        @('composite email-role uniqueness', "SELECT COUNT(*) FROM (SELECT index_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='email_normalized,role' AND SUM(sub_part IS NOT NULL)=0) x;", '1'),
        @('legacy email uniqueness absent', "SELECT COUNT(*) FROM (SELECT index_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='email') x;", '0'),
        @('email operation lock shape', "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='email_operation_locks' AND ((column_name='email_normalized' AND data_type='varchar' AND character_maximum_length=255 AND is_nullable='NO' AND column_key='PRI') OR (column_name='created_at' AND data_type='datetime' AND datetime_precision=6 AND is_nullable='NO'));", '2'),
        @('email operation lock primary key', "SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='email_operation_locks' AND index_name='PRIMARY';", '1'),
        @('normalized email values valid', "SELECT COUNT(*) FROM users WHERE email_normalized IS NULL OR email_normalized='' OR BINARY email_normalized<>BINARY LOWER(TRIM(email));", '0'),
        @('normalized email-role duplicates absent', 'SELECT COUNT(*) FROM (SELECT email_normalized,role FROM users GROUP BY email_normalized,role HAVING COUNT(*)>1) d;', '0')
    )
    foreach ($entry in $checks) {
        try {
            $value = Invoke-Sql $entry[1]
            Require ($value -ceq $entry[2]) ("Current Phase 12.3 assertion failed: " + $entry[0])
        } catch {
            Note ('SANITIZED ASSERTION FAILURE: ' + $entry[0])
            throw
        }
    }
    Require ((Invoke-Sql "SELECT COUNT(*) FROM users WHERE id IN (6,31,37);") -eq '3') 'Protected accounts 6, 31 and 37 are not all present.'
}

$Report=$null; $DiagnosticPath=$null; $IdentityStep='not-started'; $Password=$null; $ClonePassword=$null; $CloneProcess=$null; $CloneIdentity=$null; $RunDirectory=$null
$Stage='prerequisites'; $MigrationStarted=$false; $Failed=$false
try {
    $diagnosticDirectory=Join-Path $BackendRoot 'target/phase123-local-diagnostics'
    New-Item -ItemType Directory -Path $diagnosticDirectory -Force | Out-Null
    $DiagnosticPath=Join-Path $diagnosticDirectory (([guid]::NewGuid().ToString()) + '.txt')
    # Persist before any connection, including identity-stage failure.
    Set-Content -LiteralPath $DiagnosticPath -Value 'Local Phase 12.3 workflow: sanitized diagnostics only.' -Encoding UTF8
    Note "Diagnostics: $DiagnosticPath"
    Require ((Get-FileHash -LiteralPath $Migration -Algorithm SHA256).Hash -ceq $MigrationHash) 'Verified migration file changed; review before proceeding.'
    Initialize-LocalMySqlClient
    $Dump=Join-Path (Split-Path $Mysql -Parent) 'mysqldump.exe'
    Require ((Test-Path -LiteralPath $Mysqld) -and (Test-Path -LiteralPath $Dump)) 'Matching local mysql/mysqld/mysqldump tools required.'
    Confirm-Exact 'Approve read-only identity inspection on LOCAL 127.0.0.1:3306 as root. This does not approve backup, restore or migration.' 'CHECK-LOCAL-IDENTITY'
    Set-LocalStage 'identity'
    $Identity = Connect-LocalMySql $ExpectedServerUuid $ExpectedDataDirectory
    Note "Target: 127.0.0.1:3306/rupeeflow; account=$($Identity.Account); version=$($Identity.Version); UUID=$($Identity.Uuid); datadir=$($Identity.DataDir)"
    if ($IdentityOnly) { Note 'PASS: read-only local server identity verified. No backup, rehearsal, preflight or migration executed.'; return }
    Confirm-Exact 'Independently check this UUID/datadir against your local MySQL installation. Confirm this is a LOCAL DEVELOPMENT server, not production, and all backend instances, jobs and other writers are stopped. Approve backup and a private restore rehearsal only.' "PREPARE-LOCAL-$($Identity.Uuid)"
    Assert-Quiet
    $Stage='read-only preflight'
    if ($BackupRestoreOnly) { Assert-CurrentPhase123 } else { Assert-Legacy }
    $Columns=[ordered]@{}
    $metadata=Invoke-Sql "SELECT CONCAT(table_name,'|',column_name) FROM information_schema.columns WHERE table_schema=DATABASE() ORDER BY table_name,ordinal_position;"
    foreach ($line in ($metadata -split "`r?`n")) {
        Require ($line -match '^([a-zA-Z0-9_]+)\|([a-zA-Z0-9_]+)$') 'Unexpected identifier; manual review required.'
        $table=$Matches[1]; $column=$Matches[2]
        if (-not $Columns.Contains($table)) { $Columns[$table]=@() }
        $Columns[$table]+=$column
    }
    Require ($Columns.Contains('users') -and $Columns.Contains('transactions') -and $Columns.Contains('refresh_tokens')) 'Required application tables are missing.'
    $RunDirectory=Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) ('RupeeFlow-LocalMigration-' + [guid]::NewGuid())
    New-Item -ItemType Directory -Path $RunDirectory | Out-Null
    $acl=Get-Acl -LiteralPath $RunDirectory
    $acl.SetAccessRuleProtection($true,$false)
    $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new([Security.Principal.WindowsIdentity]::GetCurrent().User,'FullControl','ContainerInherit,ObjectInherit','None','Allow'))
    Set-Acl -LiteralPath $RunDirectory -AclObject $acl
    $Report=Join-Path $RunDirectory 'report.txt'
    Note "Identity verified: local rupeeflow; UUID=$($Identity.Uuid); backup/rehearsal directory=$RunDirectory"
    $Stage='backup'
    $Before=Get-RowSnapshot
    $Preserved=Get-RowSnapshot -AfterMigration
    $ProtectedBefore=Get-ProtectedAccountSnapshot
    $Backup=Join-Path $RunDirectory 'rupeeflow-before.sql'
    Require (-not (Test-Path -LiteralPath $NoLoginFile)) 'Unexpected login-file override exists.'
    $result=Invoke-ChildProcess -FilePath $Dump -Arguments @('--no-defaults','--protocol=TCP','--host=127.0.0.1','--port=3306','--user=root','--single-transaction','--quick','--hex-blob','--order-by-primary','--set-gtid-purged=OFF','--no-tablespaces','--default-character-set=utf8mb4',"--result-file=$Backup",'rupeeflow') -Environment @{ MYSQL_PWD=$Password; MYSQL_TEST_LOGIN_FILE=$NoLoginFile }
    Require ($result.ExitCode -eq 0 -and (Get-Item -LiteralPath $Backup).Length -gt 0) 'Backup failed; do not migrate.'
    $BackupHash=(Get-FileHash -LiteralPath $Backup -Algorithm SHA256).Hash
    Note "Backup created; SHA256=$BackupHash. Contains private data; do not share or commit."
    # No CREATE DATABASE/USE emitted by this single-schema dump; restore only on our new server.
    $Stage='isolated restore rehearsal'
    $CloneData=Join-Path $RunDirectory 'restore-data'
    $CloneLog=Join-Path $RunDirectory 'restore-server.log'
    $basedir=Split-Path (Split-Path $Mysql -Parent) -Parent
    $result=Invoke-ChildProcess -FilePath $Mysqld -Arguments @('--no-defaults','--initialize-insecure',"--basedir=$basedir","--datadir=$CloneData","--log-error=$CloneLog")
    Require ($result.ExitCode -eq 0) 'Rehearsal initialization failed.'
    $ClonePassword=[guid]::NewGuid().ToString('N')+[guid]::NewGuid().ToString('N')
    $Init=Join-Path $RunDirectory 'restore-init.sql'
    [IO.File]::WriteAllText($Init,"ALTER USER 'root'@'localhost' IDENTIFIED BY '$ClonePassword';",[Text.UTF8Encoding]::new($false))
    $probe=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
    $probe.Start(); $ClonePort=$probe.LocalEndpoint.Port; $probe.Stop()
    Require ($ClonePort -ge 49152 -and $ClonePort -le 65535) 'Rehearsal port outside allowed range.'
    $arguments=@('--no-defaults',"--basedir=$basedir","--datadir=$CloneData","--port=$ClonePort",'--bind-address=127.0.0.1','--mysqlx=OFF','--skip-log-bin','--event-scheduler=OFF',"--log-error=$CloneLog","--init-file=$Init")
    $CloneProcess=Start-Process -FilePath $Mysqld -ArgumentList (($arguments | ForEach-Object { Quote-WindowsArgument $_ }) -join ' ') -WindowStyle Hidden -PassThru
    Note "Rehearsal started: PID=$($CloneProcess.Id); loopback port=$ClonePort; datadir=$CloneData. Never use these details for the installed service."
    for ($i=0; $i -lt 60; $i++) {
        try { $CloneIdentity=Read-Identity -Clone; break } catch { Start-Sleep -Milliseconds 500 }
    }
    Require ($null -ne $CloneIdentity) 'Rehearsal server did not become ready.'
    Require ($CloneIdentity.DataDir -ieq [IO.Path]::GetFullPath($CloneData) -and $CloneIdentity.Uuid -cne $Identity.Uuid -and $CloneIdentity.Port -eq $ClonePort) 'Wrong rehearsal server.'
    Assert-Identity $CloneIdentity -Clone
    Remove-Item -LiteralPath $Init
    $null=Invoke-Sql 'CREATE DATABASE rupeeflow CHARACTER SET utf8mb4;' -Clone -NoDatabase
    $null=Invoke-Sql ([IO.File]::ReadAllText($Backup)) -Clone
    Require ((Get-RowSnapshot -Clone) -ceq $Before) 'Restored backup differs from original rows; do not migrate.'
    Require ((Get-ProtectedAccountSnapshot -Clone) -ceq $ProtectedBefore) 'Protected account rows differ after restore; do not migrate.'
    Assert-Identity $Identity; Assert-Quiet
    Require ((Get-RowSnapshot) -ceq $Before) 'Source changed during backup/rehearsal; do not migrate.'
    Note 'Backup restored successfully on a separate local MySQL instance; all original table row fingerprints match (including account IDs and financial records).'
    if ($BackupRestoreOnly) {
        Note 'PASS: backup and isolated restore verification completed; original local rupeeflow was not modified and migration was not approved.'
        return
    }
    $Stage='owner migration approval'
    Note 'READY FOR OWNER APPROVAL. Target has not been migrated. DDL auto-commits; failure requires inspection, not a blind rerun. Active refresh sessions will be revoked; users must sign in again. users.updated_at may advance during backfill.'
    Confirm-Exact "Approve applying the verified migration ONLY to local rupeeflow on UUID $($Identity.Uuid). Backup and restore verification passed. Keep all writers stopped." "MIGRATE-LOCAL-RUPEEFLOW-$($Identity.Uuid)"
    $Stage='final preflight'
    Assert-Identity $Identity; Assert-Quiet; Assert-Legacy
    Require ((Get-RowSnapshot) -ceq $Before) 'Data changed since approval preparation.'
    Require ((Get-FileHash -LiteralPath $Backup -Algorithm SHA256).Hash -ceq $BackupHash) 'Backup changed.'
    Require ((Get-FileHash -LiteralPath $Migration -Algorithm SHA256).Hash -ceq $MigrationHash) 'Migration changed.'
    $Stage='migration'; Note 'MIGRATION STARTED (DDL is not transactionally reversible).'; $MigrationStarted=$true
    $null=Invoke-Sql ([IO.File]::ReadAllText($Migration))
    $Stage='postflight'; Assert-Identity $Identity; Assert-Compatible
    Require ((Get-RowSnapshot -AfterMigration) -ceq $Preserved) 'Preserved row fingerprints differ; keep backend stopped.'
    Note 'PASS: Phase 12.3 schema compatibility, session revocation, original account/ID/financial row preservation verified. Start the existing backend with Hibernate validate for full ORM compatibility confirmation. No regression tests needed.'
} catch {
    $Failed=$true
    Note ('STOPPED: ' + (Get-LocalFailure $_))
    if ($MigrationStarted) { Note 'Migration may be partial. Keep the backend stopped. Retain backup/report; inspect schema before any separately approved recovery. Never rerun automatically.' }
} finally {
    if ($null -ne $CloneProcess) {
        try {
            $CloneProcess.Refresh()
            if (-not $CloneProcess.HasExited) {
                if ($CloneIdentity) { Assert-Identity $CloneIdentity -Clone; $null=Invoke-Sql 'SHUTDOWN;' -Clone -NoDatabase }
                else { Stop-Process -InputObject $CloneProcess -ErrorAction Stop }
                Require ($CloneProcess.WaitForExit(10000)) 'Rehearsal process did not stop.'
            }
            Note 'Private rehearsal MySQL stopped. Backup and restored datadir retained; no automatic deletion.'
        } catch { $Failed=$true; Note ('Shutdown diagnostic: ' + (Get-LocalFailure $_)); Note "Rehearsal shutdown unconfirmed. Inspect ONLY process $($CloneProcess.Id), loopback port $ClonePort and $RunDirectory. Do not stop the installed service." }
    }
    $Password=$null; $ClonePassword=$null
    if ($RunDirectory) { Note "Private evidence: $RunDirectory" }
}
if ($Failed) { exit 1 }

[CmdletBinding()]
param(
  [string]$DatabaseUser = 'root',
  [string]$DatabaseName = 'rupeeflow',
  [string]$dbHost = '127.0.0.1',
  [int]$Port = 3306,
  [string]$ExpectedServerUuid = '74ae5a11-76ee-11f1-8034-246a0e1df9ba',
  [string]$ExpectedDataDirectory = 'C:\ProgramData\MySQL\MySQL Server 8.0\Data',
  [string]$BackupDirectory,
  [string]$DiagnosticPath,
  [int]$ExpectedPort = 3306,
  [switch]$TestForceSqlFailure,
  [switch]$IdentityOnly
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'local-phase123-mysql.ps1')

if ([string]::IsNullOrWhiteSpace($DiagnosticPath)) {
  $fileName = if ($IdentityOnly) { 'cleanup-identity-diagnostic.txt' } else { 'cleanup-local-approved-diagnostic.txt' }
  $DiagnosticPath = Join-Path $BackendRoot "target\$fileName"
}

function Assert-CleanupDatabase($Identity) {
  # This probe also exercises --database=rupeeflow, used by every cleanup query.
  $sql = "SELECT CONCAT(DATABASE(),'|',CURRENT_USER(),'|',@@server_uuid,'|',@@port,'|',@@session.foreign_key_checks);"
  $rows = Invoke-Sql $sql -AsRows
  Require ($rows.Count -eq 1 -and $rows[0] -ceq "rupeeflow|root@localhost|$($Identity.Uuid)|3306|1") 'Schema, account, server identity or foreign-key checks differ from the verified target.'
}

$Password = $null
$Stage = 'client'
$IdentityStep = 'not-started'
try {
  # A parameter override must never silently redirect the shared local connection.
  Require ($dbHost -ceq '127.0.0.1' -and $Port -eq 3306 -and $ExpectedPort -eq 3306 -and
           $DatabaseUser -ceq 'root' -and $DatabaseName -ceq 'rupeeflow') 'Only local root on 127.0.0.1:3306/rupeeflow is supported.'
  Require ($ExpectedServerUuid -ceq '74ae5a11-76ee-11f1-8034-246a0e1df9ba' -and
           $ExpectedDataDirectory.TrimEnd('\') -ieq 'C:\ProgramData\MySQL\MySQL Server 8.0\Data') 'Unexpected local UUID or datadir configuration.'
  Initialize-LocalMySqlClient
  $Stage = 'identity'
  $identity = Connect-LocalMySql $ExpectedServerUuid $ExpectedDataDirectory
  $Stage = 'schema-access'
  Assert-CleanupDatabase $identity
  Write-Host "Verified local MySQL $($identity.Version) on 127.0.0.1:3306/rupeeflow as root@localhost. UUID, datadir, listener and foreign-key checks match."
  if ($IdentityOnly) {
    Write-Host 'PASS - read-only identity check complete. Cleanup was not started.'
    return
  }

  $Stage = 'backup'
  if ([string]::IsNullOrWhiteSpace($BackupDirectory)) {
    $latest = Get-ChildItem -LiteralPath $env:LOCALAPPDATA -Filter 'RupeeFlow-LocalMigration-*' -Directory |
      Sort-Object LastWriteTime -Descending | Select-Object -First 1
    Require ($null -ne $latest) 'No private backup directory was found.'
    $BackupDirectory = $latest.FullName
  }
  $backup = Join-Path $BackupDirectory 'rupeeflow-before.sql'
  Require (Test-Path -LiteralPath $backup -PathType Leaf) 'Private backup SQL was not found.'
  $backupHash = (Get-FileHash -LiteralPath $backup -Algorithm SHA256).Hash
  $report = Get-Content -LiteralPath (Join-Path $BackupDirectory 'report.txt') -Raw -Encoding UTF8
  Require ($report.Contains("UUID=$($identity.Uuid);") -and $report.Contains("Backup created; SHA256=$backupHash.") -and
           $report.Contains('PASS: backup and isolated restore verification completed;')) 'Backup does not match the local restore evidence.'
$beforeSql=@"
SELECT 'PROTECTED',u.id,u.role,u.status FROM users u WHERE u.id IN (6,31,37) ORDER BY u.id;
SELECT 'CROSS_OWNER',
 (SELECT COUNT(*) FROM split_settlements ss JOIN split_participants sp ON sp.id=ss.participant_id JOIN split_expenses se ON se.id=sp.split_expense_id JOIN transactions t ON t.id=ss.transaction_id WHERE (se.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND t.user_id IN (6,31,37)) OR (se.user_id IN (6,31,37) AND t.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36))),
 (SELECT COUNT(*) FROM bill_payments bp JOIN recurring_bills b ON b.id=bp.bill_id JOIN transactions t ON t.id=bp.transaction_id WHERE (b.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND t.user_id IN (6,31,37)) OR (b.user_id IN (6,31,37) AND t.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)));
SELECT 'CROSS',
 (SELECT COUNT(*) FROM transactions t JOIN categories c ON c.id=t.category_id WHERE t.user_id IN (6,31,37) AND c.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)),
 (SELECT COUNT(*) FROM transactions t JOIN income_sources s ON s.id=t.income_source_id WHERE t.user_id IN (6,31,37) AND s.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36));
"@
$deleteSql=@"
START TRANSACTION;
SET @guard=(SELECT COUNT(*) FROM users WHERE id IN (6,31,37));
SET @cross=(SELECT (SELECT COUNT(*) FROM split_settlements ss JOIN split_participants sp ON sp.id=ss.participant_id JOIN split_expenses se ON se.id=sp.split_expense_id JOIN transactions t ON t.id=ss.transaction_id WHERE (se.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND t.user_id IN (6,31,37)) OR (se.user_id IN (6,31,37) AND t.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)))+(SELECT COUNT(*) FROM bill_payments bp JOIN recurring_bills b ON b.id=bp.bill_id JOIN transactions t ON t.id=bp.transaction_id WHERE (b.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND t.user_id IN (6,31,37)) OR (b.user_id IN (6,31,37) AND t.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)))+(SELECT COUNT(*) FROM transactions t JOIN categories c ON c.id=t.category_id WHERE t.user_id IN (6,31,37) AND c.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36))+(SELECT COUNT(*) FROM transactions t JOIN income_sources s ON s.id=t.income_source_id WHERE t.user_id IN (6,31,37) AND s.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)));
DELETE FROM savings_contributions WHERE goal_id IN (SELECT id FROM savings_goals WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)) AND @guard=3 AND @cross=0;
DELETE FROM challenge_entries WHERE challenge_id IN (SELECT id FROM saving_challenges WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)) AND @guard=3 AND @cross=0;
DELETE FROM split_settlements WHERE participant_id IN (SELECT sp.id FROM split_participants sp JOIN split_expenses se ON se.id=sp.split_expense_id WHERE se.user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)) AND @guard=3 AND @cross=0;
DELETE FROM bill_payments WHERE bill_id IN (SELECT id FROM recurring_bills WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)) AND @guard=3 AND @cross=0;
DELETE FROM split_participants WHERE split_expense_id IN (SELECT id FROM split_expenses WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36)) AND @guard=3 AND @cross=0;
DELETE FROM bill_payments WHERE @guard=3 AND @cross=0 AND bill_id IN (SELECT id FROM recurring_bills WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36));
DELETE FROM recurring_bills WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM split_expenses WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM savings_goals WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM saving_challenges WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM transactions WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM budgets WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM income_sources WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM categories WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM financial_profiles WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM notifications WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM refresh_tokens WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM password_reset_tokens WHERE user_id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
DELETE FROM users WHERE id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) AND @guard=3 AND @cross=0;
COMMIT;
SELECT 'REMAINING',COUNT(*) FROM users;
"@
$protectedDataSql=@"
SELECT u.id,
 (SELECT COUNT(*) FROM financial_profiles x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM income_sources x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM categories x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM transactions x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM budgets x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM savings_goals x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM saving_challenges x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM recurring_bills x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM split_expenses x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM refresh_tokens x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM password_reset_tokens x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM notifications x WHERE x.user_id=u.id)
FROM users u WHERE u.id IN (6,31,37) ORDER BY u.id;
"@
  $Stage = 'preflight'
  Assert-Quiet
  $pre = Invoke-Sql $beforeSql -AsRows
  foreach ($expected in @('6\tUSER','31\tUSER','37\tADMIN')) {
    Require (@($pre -cmatch ("^PROTECTED\t" + $expected + "\t(ACTIVE|INACTIVE)$")).Count -eq 1) 'Protected account identity check failed.'
  }
  foreach ($label in @('CROSS_OWNER','CROSS')) {
    Require (@($pre -ceq "$label`t0`t0").Count -eq 1) 'Unsafe or missing cross-account reference result.'
  }
  Require ($pre.Count -eq 5) 'Unexpected preflight response.'
  $candidateCount = Invoke-Sql "SELECT COUNT(*) FROM users WHERE id IN (1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36);" -AsRows
  Require ($candidateCount.Count -eq 1 -and $candidateCount[0] -ceq '33') 'Candidate account set is incomplete. Inspect the current state before retrying.'
  $unexpected = Invoke-Sql "SELECT id FROM users WHERE id NOT IN (6,31,37,1,2,3,4,5,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21,22,23,24,25,26,27,28,29,30,33,34,35,36) ORDER BY id;" -AsRows
  Require ($unexpected.Count -eq 0) 'Unapproved account IDs exist.'
  $protectedBefore = Invoke-Sql $protectedDataSql -AsRows
  Require ($protectedBefore.Count -eq 3) 'Missing protected data snapshot.'
  $Stage = 'approval'
  Confirm-Exact 'Remove only demo IDs 1-5, 7-30, 33-36 from local rupeeflow. Preserve IDs 6, 31, 37.' 'DELETE-LOCAL-DEMO-33'
  $Stage = 'recheck'
  Assert-Identity $identity
  Assert-CleanupDatabase $identity
  Assert-Quiet
  Require ((Get-FileHash -LiteralPath $backup -Algorithm SHA256).Hash -ceq $backupHash) 'Backup changed after preflight.'
  $Stage = 'transaction'
  $runSql=$deleteSql
  if ($TestForceSqlFailure) { $runSql=$runSql.Replace('START TRANSACTION;','START TRANSACTION; SELECT * FROM rupeeflow_forced_failure_test;') }
  $null = Invoke-Sql $runSql
  $Stage = 'post-commit'
  $post = Invoke-Sql "SELECT id,role,status FROM users ORDER BY id;" -AsRows
  Require ($post.Count -eq 3) 'Post-cleanup account count is not exactly three.'
  $expectedPost = @($pre -cmatch '^PROTECTED\t' -creplace '^PROTECTED\t','')
  Require (($post -join "`n") -ceq ($expectedPost -join "`n")) 'Protected account verification failed after cleanup.'
  $protectedAfter = Invoke-Sql $protectedDataSql -AsRows
  Require (($protectedAfter -join "`n") -ceq ($protectedBefore -join "`n")) 'Protected account counts changed after cleanup.'
  Write-Host 'PASS - approved candidate cleanup completed. Protected IDs 6, 31 and 37 remain.'
} catch {
  $failure = Get-LocalFailure $_
  if ($Stage -in @('transaction','post-commit')) {
    $failure += ' Check current state read-only before any retry. A commit may have occurred.'
  }
  try {
    $parent = Split-Path -Parent ([IO.Path]::GetFullPath($DiagnosticPath))
    if (!(Test-Path -LiteralPath $parent)) { New-Item -ItemType Directory -Path $parent -Force | Out-Null }
    $diagnostic = @('Local cleanup sanitized diagnostic', ('UTC=' + [DateTime]::UtcNow.ToString('o')), ('Error=' + $failure))
    [IO.File]::WriteAllLines($DiagnosticPath, $diagnostic, [Text.UTF8Encoding]::new($false))
  } catch { Write-Warning 'Could not save the sanitized diagnostic.' }
  throw $failure
} finally { $Password = $null }

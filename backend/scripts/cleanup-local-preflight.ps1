[CmdletBinding()]
param(
  [string]$DatabaseUser = 'rupeeflow_user',
  [string]$DatabaseName = 'rupeeflow',
  [string]$dbHost = '127.0.0.1',
  [int]$Port = 3306,
  [string]$OutputPath = (Join-Path $PSScriptRoot '..\target\cleanup-preflight-sanitized.txt')
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

if ($dbHost -notin @('127.0.0.1','localhost','::1') -or $DatabaseName -ne 'rupeeflow') {
  throw 'This preflight permits only the local rupeeflow development database.'
}
$mysql = (Get-Command mysql.exe -CommandType Application -ErrorAction Stop).Source
$candidateIds = @(1..5 + 7..30 + 33..36)
$protectedIds = @(6,31,37)
$candidateSql = ($candidateIds -join ',')
$protectedSql = ($protectedIds -join ',')

function Convert-SecureStringToPlainText([Security.SecureString]$Value) {
  $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
  try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}
function Invoke-ReadOnlySql([string]$Sql, [string]$Password) {
  $process = [Diagnostics.Process]::new()
  try {
    $info = $process.StartInfo
    $info.FileName = $mysql
    $info.Arguments = "--no-defaults --protocol=TCP --host=$dbHost --port=$Port --user=$DatabaseUser --database=$DatabaseName --batch --skip-column-names --default-character-set=utf8mb4"
    $info.UseShellExecute = $false; $info.CreateNoWindow = $true
    $info.RedirectStandardInput = $true; $info.RedirectStandardOutput = $true; $info.RedirectStandardError = $true
    $info.EnvironmentVariables['MYSQL_PWD'] = $Password
    if (!$process.Start()) { throw 'Could not start local MySQL client.' }
    $outTask = $process.StandardOutput.ReadToEndAsync(); $errTask = $process.StandardError.ReadToEndAsync()
    $process.StandardInput.Write($Sql); $process.StandardInput.Close(); $process.WaitForExit()
    $output = $outTask.GetAwaiter().GetResult(); $null = $errTask.GetAwaiter().GetResult()
    if ($process.ExitCode) { throw 'Local read-only MySQL query failed.' }
    return @($output -split "`r?`n" | Where-Object { $_ -ne '' })
  } finally { $process.Dispose(); $Password = $null }
}

$sql = @"
SELECT 'DATABASE_IDENTITY',DATABASE(),@@hostname,@@port;
SELECT 'ACCOUNT_COUNTS',u.id,u.role,u.status,
 (SELECT COUNT(*) FROM financial_profiles x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM income_sources x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM categories x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM transactions x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM budgets x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM savings_goals x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM savings_contributions x JOIN savings_goals y ON y.id=x.goal_id WHERE y.user_id=u.id),
 (SELECT COUNT(*) FROM saving_challenges x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM challenge_entries x JOIN saving_challenges y ON y.id=x.challenge_id WHERE y.user_id=u.id),
 (SELECT COUNT(*) FROM recurring_bills x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM bill_payments x JOIN recurring_bills y ON y.id=x.bill_id WHERE y.user_id=u.id),
 (SELECT COUNT(*) FROM split_expenses x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM split_participants x JOIN split_expenses y ON y.id=x.split_expense_id WHERE y.user_id=u.id),
 (SELECT COUNT(*) FROM split_settlements x JOIN split_participants y ON y.id=x.participant_id JOIN split_expenses z ON z.id=y.split_expense_id WHERE z.user_id=u.id),
 (SELECT COUNT(*) FROM refresh_tokens x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM password_reset_tokens x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM notifications x WHERE x.user_id=u.id)
 FROM users u WHERE u.id IN ($candidateSql) ORDER BY u.id;
SELECT 'PROTECTED_COUNTS',u.id,u.role,u.status,
 (SELECT COUNT(*) FROM financial_profiles x WHERE x.user_id=u.id),(SELECT COUNT(*) FROM income_sources x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM categories x WHERE x.user_id=u.id),(SELECT COUNT(*) FROM transactions x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM budgets x WHERE x.user_id=u.id),(SELECT COUNT(*) FROM savings_goals x WHERE x.user_id=u.id),
 (SELECT COUNT(*) FROM refresh_tokens x WHERE x.user_id=u.id),(SELECT COUNT(*) FROM password_reset_tokens x WHERE x.user_id=u.id)
 FROM users u WHERE u.id IN ($protectedSql) ORDER BY u.id;
SELECT 'CROSS_SPLIT_SETTLEMENTS',COUNT(*) FROM split_settlements ss
 JOIN split_participants sp ON sp.id=ss.participant_id JOIN split_expenses se ON se.id=sp.split_expense_id
 JOIN transactions t ON t.id=ss.transaction_id
 WHERE (se.user_id IN ($candidateSql) AND t.user_id IN ($protectedSql)) OR (se.user_id IN ($protectedSql) AND t.user_id IN ($candidateSql));
SELECT 'CROSS_SPLIT_EXPENSES',COUNT(*) FROM split_expenses se JOIN split_participants sp ON sp.split_expense_id=se.id
 WHERE se.user_id IN ($candidateSql) AND EXISTS (SELECT 1 FROM split_expenses protected_se WHERE protected_se.user_id IN ($protectedSql) AND protected_se.id=se.id);
SELECT 'CROSS_BILL_PAYMENTS',COUNT(*) FROM bill_payments bp JOIN recurring_bills b ON b.id=bp.bill_id JOIN transactions t ON t.id=bp.transaction_id
 WHERE (b.user_id IN ($candidateSql) AND t.user_id IN ($protectedSql)) OR (b.user_id IN ($protectedSql) AND t.user_id IN ($candidateSql));
SELECT 'FK_ORPHANS',
 (SELECT COUNT(*) FROM transactions t LEFT JOIN users u ON u.id=t.user_id WHERE u.id IS NULL),
 (SELECT COUNT(*) FROM split_settlements ss LEFT JOIN transactions t ON t.id=ss.transaction_id WHERE t.id IS NULL),
 (SELECT COUNT(*) FROM bill_payments bp LEFT JOIN transactions t ON t.id=bp.transaction_id WHERE t.id IS NULL);
"@

$password = $null
try {
  $password = Convert-SecureStringToPlainText (Read-Host "Local MySQL password for $DatabaseUser (hidden)" -AsSecureString)
  $report = [System.Collections.Generic.List[string]]::new()
  $report.Add("READ-ONLY cleanup preflight for local $DatabaseName at $dbHost`:$Port")
  $report.Add("Protected IDs: $($protectedIds -join ', '); proposed deletion IDs: $($candidateIds -join ', ')")
  foreach ($line in (Invoke-ReadOnlySql $sql $password)) { $report.Add($line) }
  $report.Add('PASS: no write statements were issued.')
  $report.Add('BACKUP PLAN (not executed): mysqldump --single-transaction --routines --triggers --events --databases rupeeflow > <private-backup.sql>')
  $report.Add('RESTORE TEST PLAN (not executed): restore to a separate local disposable database, then compare protected IDs 6,31,37 and their row counts before any deletion approval.')
  $report.Add('ROLLBACK PLAN (not executed): stop local writes, retain the original database, validate the separate restore, and use only a reviewed controlled restore if rollback is approved.')
  $outputDirectory = Split-Path -Parent $OutputPath
  if (!(Test-Path -LiteralPath $outputDirectory)) { New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null }
  $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
  [IO.File]::WriteAllLines((Join-Path $outputDirectory (Split-Path -Leaf $OutputPath)), $report, $utf8NoBom)
  foreach ($line in $report) { Write-Host $line }
  Write-Host "Sanitized report saved to $OutputPath"
} finally { $password = $null }

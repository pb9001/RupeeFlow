[CmdletBinding()]
param(
  [string]$DatabaseUser = 'rupeeflow_user',
  [string]$DatabaseName = 'rupeeflow',
  [string]$dbHost = '127.0.0.1',
  [int]$Port = 3306,
  [long[]]$CandidateIds = @(1..5 + 7..31 + 33..36)
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

if ($dbHost -notin @('127.0.0.1', 'localhost', '::1') -or $DatabaseName -ne 'rupeeflow') {
  throw 'This utility permits only the local rupeeflow development database.'
}
$mysql = (Get-Command mysql.exe -CommandType Application -ErrorAction Stop).Source

function Convert-SecureStringToPlainText([Security.SecureString]$Value) {
  $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
  try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}
function Mask-Email([string]$Email) {
  $parts = $Email -split '@', 2
  if ($parts.Count -ne 2) { return '***' }
  $local = $parts[0]
  $shown = if ($local.Length -le 2) { $local.Substring(0, 1) } else { $local.Substring(0, 2) }
  return "$shown***@$($parts[1])"
}
function Convert-InventoryRow([string]$Row, [int]$RowNumber, [string[]]$Labels) {
  $expected = $Labels.Count
  if ($null -eq $Row) { throw "Inventory row $RowNumber is null; expected fields: $expected; actual fields: 0." }
  # Windows PowerShell 5.1 drops trailing empty split elements. Add a private
  # sentinel column so empty database fields remain aligned, then remove it.
  $sentinel = '__RF_FIELD_SENTINEL__'
  $null = $fields = @((($Row + "`t" + $sentinel) -split "`t", ($expected + 1)))
  if ($fields.Count -eq ($expected + 1) -and $fields[$expected] -eq $sentinel) { $null = $fields = @($fields[0..($expected - 1)]) }
  if ($fields.Count -ne $expected) {
    throw "Unexpected account/dependency response at row $RowNumber. Expected fields: $expected; actual fields: $($fields.Count)."
  }
  $record = [ordered]@{}
  for ($i = 0; $i -lt $expected; $i++) {
    if ($i -ge $fields.Count -or $i -ge $Labels.Count) {
      throw "Inventory mapping bounds failure at row $RowNumber, column index $i. Expected fields: $expected; actual fields: $($fields.Count)."
    }
    $null = $record[$Labels[$i]] = $fields[$i]
  }
  $null = $record.Email = Mask-Email $fields[2]
  return [pscustomobject]$record
}
function Invoke-ReadOnlySql([string]$Sql, [string]$Password) {
  $process = [Diagnostics.Process]::new()
  try {
    $info = $process.StartInfo
    $info.FileName = $mysql
    $info.Arguments = "--no-defaults --protocol=TCP --host=$dbHost --port=$Port --user=$DatabaseUser --database=$DatabaseName --batch --skip-column-names --default-character-set=utf8mb4"
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardInput = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    # Set MYSQL_PWD on the child process explicitly. This avoids the Windows
    # PowerShell 5.1 native-pipeline environment edge case while keeping the
    # password out of mysql.exe arguments and output.
    $info.EnvironmentVariables['MYSQL_PWD'] = $Password
    if (!$process.Start()) { throw 'Could not start local MySQL client.' }
    $outputTask = $process.StandardOutput.ReadToEndAsync()
    $errorTask = $process.StandardError.ReadToEndAsync()
    $process.StandardInput.Write($Sql)
    $process.StandardInput.Close()
    $process.WaitForExit()
    $output = $outputTask.GetAwaiter().GetResult()
    $null = $errorTask.GetAwaiter().GetResult()
    if ($process.ExitCode) { throw 'Local read-only MySQL query failed.' }
    return @($output -split "`r?`n" | Where-Object { $_ -ne '' })
  }
  finally { $process.Dispose(); $Password = $null }
}

$password = $null
try {
  $password = Convert-SecureStringToPlainText (Read-Host "Local MySQL password for $DatabaseUser (hidden)" -AsSecureString)
  $idList = ($CandidateIds | Sort-Object -Unique | ForEach-Object {
    if ($_ -in @(6,37) -or $_ -lt 1) { throw "Candidate IDs may not include protected IDs 6 or 37, or invalid IDs." }
    [string]$_
  }) -join ','
  $rows = Invoke-ReadOnlySql @"
SELECT u.id,u.full_name,u.email,u.role,u.status,DATE_FORMAT(u.created_at,'%Y-%m-%d %H:%i:%s'),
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
FROM users u WHERE u.id IN ($idList) ORDER BY u.id;
"@ $password
  Write-Host 'READ-ONLY candidate account/dependency inventory for local rupeeflow (email masked; no credentials displayed)'
  Write-Host 'Protected and excluded from this report: ID 6 USER (Prajakt Bhosale), ID 37 ADMIN (Administrator)'
  $labels = @('Id','DisplayName','Email','Role','Status','Created','FinancialProfile','IncomeSources','Categories','Transactions','Budgets','SavingsGoals','SavingsContributions','SavingChallenges','ChallengeEntries','RecurringBills','BillPayments','SplitExpenses','SplitParticipants','SplitSettlements','RefreshTokens','PasswordResetTokens','Notifications')
  $expectedFieldCount = $labels.Count
  $rowNumber = 0
  foreach ($row in $rows) {
    $rowNumber++
    try { Convert-InventoryRow -Row $row -RowNumber $rowNumber -Labels $labels | Format-List }
    catch {
      Write-Error $_.Exception.Message
      throw 'Account/dependency field-count validation failed; no write statements were issued.'
    }
  }
  if ($rows.Count -eq 0) { Write-Host 'No candidate account IDs were found.' }
  Write-Host 'PASS: no write statements were issued.'
}
finally { $password = $null }

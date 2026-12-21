# Offline only. No database, login file or backup is opened.
param([switch]$ChildProbe)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$sample = '  synthetic!$&' + [char]0x03a9 + '  '
if ($ChildProbe) {
    if ($env:MYSQL_PWD -cne $sample -or $env:RF_PROBE_SECRET -or
        !$env:MYSQL_TEST_LOGIN_FILE -or [Console]::In.ReadToEnd() -cne 'SELECT 1;') { exit 2 }
    exit 0
}

function Assert-Probe($Condition, $Reason) {
    if (-not $Condition) { throw $Reason }
}
. (Join-Path $PSScriptRoot 'local-phase123-mysql.ps1')
# Exercise the actual Windows process/environment transport with a harmless child.
$env:RF_PROBE_SECRET = 'must-be-filtered'
$probe = Invoke-ChildProcess -FilePath (Join-Path $PSHOME 'powershell.exe') -Arguments @(
    '-NoProfile','-NonInteractive','-ExecutionPolicy','Bypass','-File',$PSCommandPath,'-ChildProbe'
) -Environment @{MYSQL_PWD=$sample; MYSQL_TEST_LOGIN_FILE=$NoLoginFile} -InputSql 'SELECT 1;'
Assert-Probe ($probe.ExitCode -eq 0 -and !$probe.Output) 'Child environment or stdin mismatch'

$tokens = $errors = $null
$source = Join-Path $PSScriptRoot 'cleanup-local-approved.ps1'
$tree = [System.Management.Automation.Language.Parser]::ParseFile($source,[ref]$tokens,[ref]$errors)
Assert-Probe (!$errors.Count) 'Cleanup script parse failure'
# Load the entry point without re-importing the real launcher over the test doubles.
$import = @($tree.EndBlock.Statements | Where-Object { $_.Extent.Text -like ". *local-phase123-mysql.ps1*" })
Assert-Probe ($import.Count -eq 1) 'Shared connection import missing'
$entry = [scriptblock]::Create($tree.Extent.Text.Replace($import[0].Extent.Text,''))
$uuid = '74ae5a11-76ee-11f1-8034-246a0e1df9ba'
$directory = 'C:\ProgramData\MySQL\MySQL Server 8.0\Data'
$encodedDir = [BitConverter]::ToString([Text.Encoding]::UTF8.GetBytes($directory)).Replace('-','')
$script:Calls = @()
$script:Prompts = 0
function Read-Host {
    param($Prompt,[switch]$AsSecureString)
    Assert-Probe $AsSecureString 'Prompt must be private'
    $script:Prompts++
    ConvertTo-SecureString $sample -AsPlainText -Force
}
function Get-Content {
    param($LiteralPath,[switch]$Raw)
    Assert-Probe ($LiteralPath -eq (Join-Path $directory 'auto.cnf')) 'Unexpected disk access'
    "server-uuid=$uuid"
}
function Get-NetTCPConnection {
    param($State,$ErrorAction)
    [pscustomobject]@{ LocalPort=3306; OwningProcess=1234 }
}
function Get-Process {
    param($Id)
    Assert-Probe ($Id -eq 1234) 'Unexpected process check'
    [pscustomobject]@{ Path=$script:Mysqld }
}
function Invoke-ChildProcess {
    param($FilePath,$Arguments,$Environment,$InputSql)
    $script:Calls += $InputSql
    Assert-Probe ($FilePath -ceq $script:Mysql -and $Environment.MYSQL_PWD -ceq $sample -and
        $Environment.MYSQL_TEST_LOGIN_FILE -ceq $NoLoginFile) 'Client path or credential transport mismatch'
    $expected = '--no-defaults --protocol=TCP --host=127.0.0.1 --port=3306 --user=root --connect-timeout=5 --batch --skip-column-names --default-character-set=utf8mb4'
    if ($InputSql -like '*RF123_ID|*') {
        $result = "RF123_ID|$uuid|3306|$encodedDir|root@localhost|8.0.46"
    } elseif ($InputSql -like '*SELECT CONCAT(DATABASE()*') {
        $expected += ' --database=rupeeflow'
        $result = "rupeeflow|root@localhost|$uuid|3306|1"
    } else { throw 'Unexpected SQL in read-only mode' }
    Assert-Probe (($Arguments -join ' ') -ceq $expected) 'Unexpected arguments'
    [pscustomobject]@{ExitCode=0; Output=$result}
}

$messages = (& $entry -IdentityOnly -BackupDirectory 'never-read' 6>&1 | Out-String)
Assert-Probe ($messages.Contains('PASS - read-only identity') -and !$messages.Contains($sample)) 'Unexpected identity output'
Assert-Probe ($script:Calls.Count -eq 3 -and $script:Prompts -eq 1) 'Unexpected identity query/prompt count'
Assert-Probe (!(($script:Calls -join ' ') -match '(?i)\b(FROM|DELETE|UPDATE|INSERT|ALTER|DROP|COMMIT|START TRANSACTION)\b')) 'Identity query scope changed'

function Invoke-ChildProcess {
    param($FilePath,$Arguments,$Environment,$InputSql)
    $script:Result
}
$Password = $sample
try {
    foreach ($count in 0,1,3) {
        $script:Result = [pscustomobject]@{ExitCode=0;Output=("1"+[char]9+[char]9+[char]13+[char]10)*$count}
        $rows = Invoke-Sql 'SELECT 1;' -AsRows
        Assert-Probe ($rows -is [array] -and $rows.Count -eq $count) 'Array length regression'
        if ($count) { Assert-Probe ($rows[0].Split([char]9).Count -eq 3) 'Empty fields lost' }
    }
    $script:Result = [pscustomobject]@{ExitCode=1;Output="ERROR 1045 (28000): $sample private-row"}
    $Stage = 'identity'
    $failure = ''
    try { $null = Read-Identity } catch { $failure = Get-LocalFailure $_ }
    Assert-Probe ($failure -match 'stage=identity.*mysql_error=1045; sqlstate=28000' -and
        !$failure.Contains($sample) -and !$failure.Contains('private-row')) 'Unsafe or incomplete diagnostic'
} finally { $Password = $null }
Write-Host "PASS - PowerShell $($PSVersionTable.PSVersion) child transport, identity-only exit, arguments, result arrays and 1045 redaction. Offline only."

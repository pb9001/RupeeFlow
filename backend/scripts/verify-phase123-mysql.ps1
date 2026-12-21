[CmdletBinding()]
param([switch]$AuthenticationOnly, [switch]$IntegrationOnly)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if ($AuthenticationOnly -and $IntegrationOnly) { throw 'Choose only one verification mode.' }

$ProjectRoot = 'E:\RupeeFlow'
$BackendRoot = Join-Path $ProjectRoot 'backend'
$MigrationScript = Join-Path $BackendRoot 'src\main\resources\db\migration\V12_3_email_role_identity.sql'
$MigrationFixtures = Join-Path $BackendRoot 'src\test\resources\mysql\phase123'
$ReportPath = Join-Path $BackendRoot 'target\phase123-mysql-verification-report.txt'
if ($IntegrationOnly) { $ReportPath = Join-Path $BackendRoot 'target\phase123-integration-verification-report.txt' }
if ($AuthenticationOnly) { $ReportPath = Join-Path $BackendRoot 'target\phase123-authentication-verification-report.txt' }
$RunId = [Guid]::NewGuid().ToString()
$RunTag = $RunId.Substring(0, 8)
$DisposableSuccessDb = 'rupeeflow_phase123_migration_test'
$DisposableFailureDb = 'rupeeflow_phase123_preflight_fail'
$DisposableDataDir = $null
$DisposableServer = $null
$TestPassword = $null
$JwtTestSecret = $null
$MySqlExe = $null
$MySqlServerExe = $null
$MySqlPort = $null
$OverallFailure = $false
$WorkflowBlocked = $false
$CleanupDeclined = $false
$Results = [System.Collections.Generic.List[string]]::new()
$Stage = 'prerequisites'
$DiagnosticPath = Join-Path $BackendRoot "target\phase123-diagnostics\$RunId.txt"

function Get-SafeWorkflowError([System.Management.Automation.ErrorRecord]$Record) {
    # Never print source lines, raw messages, command arguments or property dumps.
    $Type = $Record.Exception.GetType().Name
    # A PowerShell throw can use its entire message as the error ID.
    $Id = 'Unclassified'
    $Candidate = ($Record.FullyQualifiedErrorId -split ',')[0]
    if ($Candidate -in @('PropertyNotFoundStrict','PropertyNotFoundException','CommandNotFoundException','PathNotFound','UnauthorizedAccess','PermissionDenied','ParameterBindingException','RuntimeException','MethodInvocationException','NativeCommandError')) { $Id = $Candidate }
    $Line = $Record.InvocationInfo.ScriptLineNumber
    $Detail = ''
    if ($Record.Exception.Message -match "The property '([a-zA-Z0-9_]+)' cannot be found") {
        $Detail = "; missing property=$($Matches[1]); check empty collections under StrictMode"
    }
    return "stage=$Stage; exception=$Type; errorId=$Id; scriptLine=$Line$Detail"
}

function Add-Result([string]$Text) {
    $Entry = ('{0}  {1}' -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $Text)
    $Results.Add($Entry)
    Write-Host $Entry
    # Persist before cleanup or another interactive prompt can interrupt the run.
    try {
        New-Item -ItemType Directory -Path (Split-Path -Parent $DiagnosticPath) -Force | Out-Null
        Add-Content -LiteralPath $DiagnosticPath -Value $Entry -Encoding UTF8
    } catch { Write-Warning ("Diagnostic journal write failed: " + (Get-SafeWorkflowError $_)) }
}

function Set-WorkflowStage([string]$Name) {
    $script:Stage = $Name
    Add-Result "STAGE: $Name"
}

function Write-VerificationReport([string]$Overall) {
    $ReportDirectory = Split-Path -Parent $ReportPath
    New-Item -ItemType Directory -Path $ReportDirectory -Force | Out-Null
    $Header = @(
        'RupeeFlow Phase 12.3 MySQL verification',
        "Run ID: $RunId", "Target project: $ProjectRoot", "Overall: $Overall",
        'Credential values, JWT secrets, and raw MySQL/Maven output are intentionally excluded.', ''
    )
    $Lines = $Header + $Results.ToArray()
    $RunReportPath = Join-Path $ReportDirectory ("phase123-$RunId.txt")
    $Lines | Set-Content -LiteralPath $RunReportPath -Encoding UTF8
    $Lines | Set-Content -LiteralPath $ReportPath -Encoding UTF8
}

function Stop-Workflow([string]$Reason) {
    $script:OverallFailure = $true
    Add-Result "STOPPED: $Reason"
    Write-Host $Reason -ForegroundColor Red
    throw $Reason
}

function Get-SafeMySqlFailure([string]$Output) {
    if ($Output -match 'ERROR\s+(\d+)') {
        $Code = $Matches[1]
        $Reason = switch ($Code) {
            '1045' { 'Access denied: password or account/host matching rejected. This does not prove that a password reset is required.' }
            '1044' { 'Account was denied access to rupeeflow_test. Do not broaden grants automatically.' }
            '1049' { 'The isolated rupeeflow_test database does not exist on this server.' }
            '2002' { 'Local MySQL server connection unavailable.' }
            '2003' { 'TCP connection to the explicitly selected endpoint failed; this does not establish a primary-service failure.' }
            '1130' { 'This client host is not allowed for the test account.' }
            '1142' { 'The requested diagnostic query was denied by permissions.' }
            '3118' { 'The test account is locked.' }
            '1820' { 'The test account requires a password change.' }
            '2026' { 'TLS negotiation failed.' }
            '2059' { 'Authentication plugin could not be loaded.' }
            default { 'Unclassified MySQL failure; raw output withheld.' }
        }
        return "MySQL error ${Code}: $Reason"
    }
    return 'MySQL client failed without a recognized numeric error; raw output withheld.'
}

function Convert-SecureStringToPlainText([Security.SecureString]$Value) {
    $Pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($Pointer) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($Pointer) }
}

function Quote-WindowsArgument([string]$Value) {
    if ($Value.Length -eq 0) { return '""' }
    if ($Value -notmatch '[\s"]') { return $Value }
    # Windows argv parsing doubles backslashes before quotes and the closing quote.
    '"' + [regex]::Replace([regex]::Replace($Value, '(\\*)"', '$1$1\"'), '(\\+)$', '$1$1') + '"'
}

function Invoke-ChildProcess {
    param(
        [Parameter(Mandatory)][string]$FilePath,
        [Parameter(Mandatory)][string[]]$Arguments,
        [hashtable]$Environment = @{},
        [string]$WorkingDirectory = $BackendRoot,
        [string]$InputSql = ""
    )
    $Info = [Diagnostics.ProcessStartInfo]::new()
    $Info.FileName = $FilePath
    $Info.Arguments = (($Arguments | ForEach-Object { Quote-WindowsArgument ([string]$_) }) -join ' ')
    $Info.WorkingDirectory = $WorkingDirectory
    $Info.UseShellExecute = $false
    $Info.CreateNoWindow = $true
    $Info.RedirectStandardOutput = $true
    $Info.RedirectStandardError = $true
    $Info.RedirectStandardInput = $true
    foreach ($Name in @($Info.EnvironmentVariables.Keys)) {
        if ([string]$Name -match '(?i)(PASSWORD|PASSWD|SECRET|TOKEN|PRIVATE.?KEY|ACCESS.?KEY|MYSQL_PWD)') {
            $Info.EnvironmentVariables.Remove([string]$Name)
        }
    }
    foreach ($Name in $Environment.Keys) { $Info.EnvironmentVariables[[string]$Name] = [string]$Environment[$Name] }
    $Process = [Diagnostics.Process]::new()
    $Process.StartInfo = $Info
    if (-not $Process.Start()) { throw 'Could not start a required local tool.' }
    $OutTask = $Process.StandardOutput.ReadToEndAsync()
    $ErrorTask = $Process.StandardError.ReadToEndAsync()
    $Process.StandardInput.Write($InputSql)
    $Process.StandardInput.Close()
    $Process.WaitForExit()
    $Output = $OutTask.GetAwaiter().GetResult() + $ErrorTask.GetAwaiter().GetResult()
    $ExitCode = $Process.ExitCode
    $Process.Dispose()
    [pscustomobject]@{ ExitCode = $ExitCode; Output = $Output }
}

function Find-TestSuite([string]$ClassName, [datetime]$StartedAt) {
    $File = Join-Path $BackendRoot ("target\surefire-reports\TEST-com.rupeeflow.backend.{0}.xml" -f $ClassName)
    if (-not (Test-Path -LiteralPath $File -PathType Leaf) -or (Get-Item -LiteralPath $File).LastWriteTimeUtc -lt $StartedAt.ToUniversalTime()) { return $null }
    [xml]$Xml = Get-Content -LiteralPath $File -Raw
    # Extract only allowlisted schema diagnostics, never raw exception bodies or properties.
    $Diagnostics = [regex]::Matches($Xml.OuterXml, 'Schema validation: missing (?:table|column) \[[a-zA-Z0-9_]+\]')
    foreach ($Diagnostic in @($Diagnostics | ForEach-Object { $_.Value } | Select-Object -Unique)) {
        Add-Result ("{0} startup cause: {1}" -f $ClassName, $Diagnostic)
    }
    foreach ($Match in [regex]::Matches($Xml.OuterXml, "No qualifying bean of type '([a-zA-Z0-9_.$]+)'")) {
        Add-Result ("{0} startup cause: missing Spring bean {1}; check test webEnvironment and application configuration" -f $ClassName,$Match.Groups[1].Value)
    }
    foreach ($Match in [regex]::Matches($Xml.OuterXml, 'Caused by: ([a-zA-Z0-9_.$]+(?:Exception|Error))')) {
        Add-Result ("{0} cause type: {1}" -f $ClassName,$Match.Groups[1].Value)
    }
    foreach ($Match in [regex]::Matches($Xml.OuterXml, 'SQLState=([A-Z0-9]{5}) vendorCode=(\d+)')) {
        $Hint = if ($Match.Groups[2].Value -eq '1040') { '; connection limit reached; check test context/pool lifecycle' } else { '' }
        Add-Result ("{0}: SQLSTATE={1}; MySQL={2}{3}" -f $ClassName,$Match.Groups[1].Value,$Match.Groups[2].Value,$Hint)
    }
    foreach ($Case in $Xml.SelectNodes('/testsuite/testcase[error or failure]')) {
        $TestName = $Case.GetAttribute('name') -replace '[^a-zA-Z0-9_().\[\]-]', '?'
        foreach ($Failure in $Case.SelectNodes('error|failure')) {
            $FailureType = $Failure.GetAttribute('type')
            if ($FailureType -notmatch '^[a-zA-Z0-9_.$]+$') { $FailureType = 'Unclassified' }
            Add-Result ("{0}.{1}: {2}" -f $ClassName,$TestName,$FailureType)
        }
    }
    $Node = $Xml.DocumentElement
    [pscustomobject]@{
        Class = $ClassName
        Tests = [int]$Node.tests
        Failures = [int]$Node.failures
        Errors = [int]$Node.errors
        Skipped = [int]$Node.skipped
    }
}

function Invoke-MysqlIntegrationTests([string]$JavaHome, [string]$DatabasePassword, [string]$JwtSecret, [string]$Selector = 'Phase9MySqlIT,DualAccountMySqlConcurrencyIT,Phase123MigrationMySqlIT') {
    $Info = [Diagnostics.ProcessStartInfo]::new()
    $Info.FileName = $env:ComSpec
    $MavenWrapper = Join-Path $BackendRoot 'mvnw.cmd'
    $Info.Arguments = '/d /s /c ""{0}" -Dtest={1} test"' -f $MavenWrapper,$Selector
    $Info.WorkingDirectory = $BackendRoot
    $Info.UseShellExecute = $false
    $Info.CreateNoWindow = $true
    $Info.RedirectStandardOutput = $true
    $Info.RedirectStandardError = $true
    foreach ($Name in @($Info.EnvironmentVariables.Keys)) {
        if ([string]$Name -match '(?i)(PASSWORD|PASSWD|SECRET|TOKEN|PRIVATE.?KEY|ACCESS.?KEY|MYSQL_PWD)') {
            $Info.EnvironmentVariables.Remove([string]$Name)
        }
    }
    $Info.EnvironmentVariables.Remove('RF_TEST_PORT')
    $Info.EnvironmentVariables.Remove('RF_TEST_DATADIR')
    if ($IntegrationOnly) {
        Assert-DisposableServerIdentity
        $Info.EnvironmentVariables['RF_TEST_PORT'] = [string]$MySqlPort
        $Info.EnvironmentVariables['RF_TEST_DATADIR'] = (Join-Path $DisposableDataDir 'data')
    }
    $Info.EnvironmentVariables['DB_TEST_PASSWORD'] = $DatabasePassword
    $Info.EnvironmentVariables['JWT_TEST_SECRET'] = $JwtSecret
    $Info.EnvironmentVariables['JAVA_HOME'] = $JavaHome
    $Info.EnvironmentVariables['PATH'] = (Join-Path $JavaHome 'bin') + ';' + $env:PATH
    $Process = [Diagnostics.Process]::new()
    $Process.StartInfo = $Info
    if (-not $Process.Start()) { throw 'Could not start the Maven wrapper.' }
    $OutTask = $Process.StandardOutput.ReadToEndAsync()
    $ErrorTask = $Process.StandardError.ReadToEndAsync()
    $Process.WaitForExit()
    $Output = $OutTask.GetAwaiter().GetResult() + $ErrorTask.GetAwaiter().GetResult()
    $ExitCode = $Process.ExitCode
    $Process.Dispose()
    if ($ExitCode -ne 0) {
        Add-Result "Maven selector=$Selector; exit=$ExitCode; inspect current Surefire results."
        foreach ($Pattern in @('COMPILATION ERROR','Could not resolve dependencies','Could not transfer artifact','There are test failures','No tests matching pattern','JAVA_HOME is not defined correctly')) {
            if ($Output -match [regex]::Escape($Pattern)) { Add-Result "Maven diagnostic: $Pattern" }
        }
    }
    $Output = $null
    [pscustomobject]@{ ExitCode = $ExitCode }
}

function Invoke-TestDatabaseSql([string]$Sql) {
    if ($IntegrationOnly) { Assert-DisposableServerIdentity }
    Invoke-ChildProcess -FilePath $MySqlExe -Arguments @(
        '--no-defaults', '--connect-timeout=5', '--protocol=TCP', '--host=127.0.0.1', "--port=$(if ($IntegrationOnly) { $MySqlPort } else { 3306 })",
        '--user=rupeeflow_test_user', '--database=rupeeflow_test', '--batch',
        '--skip-column-names', "--execute=$Sql"
    ) -Environment @{ MYSQL_PWD = $TestPassword }
}

function Invoke-DisposableMySql {
    param([string[]]$Arguments)
    if ($null -eq $MySqlPort -or $MySqlPort -lt 49152 -or $MySqlPort -gt 65535) { throw 'Invalid disposable port; client was not started.' }
    Invoke-ChildProcess -FilePath $MySqlExe -Arguments (@(
        '--no-defaults', '--connect-timeout=2', '--protocol=TCP', '--host=127.0.0.1', "--port=$MySqlPort",
        '--user=root', '--batch', '--skip-column-names'
    ) + $Arguments) -Environment @{ MYSQL_PWD = '' }
}

function Invoke-MigrationFile([string]$Stage, [string]$File, [string]$Database = '') {
    Assert-DisposableServerIdentity
    $ClientArguments = @()
    if ($Database) { $ClientArguments += "--database=$Database" }
    $ClientArguments += ('--execute=SOURCE ' + $File.Replace('\','/'))
    $Result = Invoke-DisposableMySql -Arguments $ClientArguments
    if ($Result.ExitCode -ne 0) {
        $Code = 'unavailable'; $State = 'unavailable'; $Line = 'unavailable'
        if ($Result.Output -match 'ERROR\s+(\d+)\s+\(([A-Z0-9]{5})\)') { $Code=$Matches[1]; $State=$Matches[2] }
        if ($Result.Output -match '(?i)at line\s+(\d+)') { $Line=$Matches[1] }
        $Explanation = switch ($Code) {
            '1064' { 'SQL syntax rejected; inspect the indicated script line.' }
            '1049' { 'Requested disposable database was not found.' }
            '1050' { 'Table already exists; partial or repeated migration must be investigated.' }
            '1061' { 'Index name already exists.' }
            '1062' { 'Unique constraint rejected duplicate data.' }
            '1644' { 'An explicit migration guard rejected the database state.' }
            '1142' { 'Statement denied by privileges.' }
            default { 'Client or SQL execution failed; raw output withheld.' }
        }
        $Diagnostic = "Stage=$Stage; script=$([IO.Path]::GetFileName($File)); exit=$($Result.ExitCode); MySQL=$Code; SQLSTATE=$State; line=$Line; $Explanation"
        Add-Result $Diagnostic
        $DiagnosticDirectory = Join-Path $BackendRoot 'target\phase123-diagnostics'
        New-Item -ItemType Directory -Path $DiagnosticDirectory -Force | Out-Null
        Add-Content -LiteralPath (Join-Path $DiagnosticDirectory "$RunId.txt") -Value $Diagnostic -Encoding UTF8
    }
    return $Result
}

function Assert-DisposableServerIdentity {
    # Batch output escapes Windows backslashes. Hex transports the exact path
    # without depending on client display escaping or weakening path equality.
    $Identity = Invoke-DisposableMySql -Arguments @('--execute=SELECT CONCAT(VERSION(),''|'',@@port,''|'',HEX(@@datadir),''|'',@@server_uuid);')
    if ($Identity.ExitCode -ne 0) { throw ("127.0.0.1:${MySqlPort}: " + (Get-SafeMySqlFailure $Identity.Output)) }
    $Line = ($Identity.Output -split "`r?`n" | Where-Object { $_ -match '\|' } | Select-Object -First 1)
    $Parts = @($Line -split '\|', 4)
    $ExpectedDataDir = [IO.Path]::GetFullPath((Join-Path $DisposableDataDir 'data')).TrimEnd('\')
    if ($Parts.Count -ne 4) { throw 'Readiness response did not contain four identity fields.' }
    if ($Parts[0] -cne '8.0.46') { throw 'Disposable server version did not equal 8.0.46.' }
    if ($Parts[1] -cne [string]$MySqlPort) { throw 'Disposable server port did not match the reserved port.' }
    if ($Parts[2] -notmatch '^(?:[0-9A-Fa-f]{2})+$') { throw 'Disposable datadir encoding was invalid.' }
    $PathBytes = New-Object byte[] ($Parts[2].Length / 2)
    for ($Index = 0; $Index -lt $PathBytes.Length; $Index++) {
        $PathBytes[$Index] = [Convert]::ToByte($Parts[2].Substring($Index * 2, 2), 16)
    }
    $ActualDataDir = [Text.Encoding]::UTF8.GetString($PathBytes).Replace('/', '\').TrimEnd('\')
    if ($ActualDataDir -ine $ExpectedDataDir) { throw 'Disposable server datadir did not match this run; no migration authorized.' }
    if ($Parts[3] -notmatch '^[0-9a-fA-F-]{36}$') { throw 'Disposable server UUID was invalid.' }
    $Auto = Get-Content -LiteralPath (Join-Path $ExpectedDataDir 'auto.cnf') -Raw
    if ($Auto -notmatch '(?m)^server-uuid=([0-9a-fA-F-]{36})\s*$' -or $Matches[1] -ine $Parts[3]) { throw 'Disposable UUID differs from on-disk identity.' }
}

function Assert-DisposablePath {
    $TempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\')
    $Resolved = [IO.Path]::GetFullPath($DisposableDataDir)
    if ([IO.Path]::GetDirectoryName($Resolved) -ine $TempRoot -or [IO.Path]::GetFileName($Resolved) -cne "RupeeFlow-Phase123-$RunId") { throw 'Disposable path guard failed.' }
    $Entries = @(Get-Item -LiteralPath $Resolved -Force) + @(Get-ChildItem -LiteralPath $Resolved -Recurse -Force)
    if (@($Entries | Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint }).Count) { throw 'Disposable reparse point rejected.' }
}

function Assert-DisposableStopped([int]$RecordedProcessId) {
    if ($RecordedProcessId -le 0) { throw 'Missing disposable process identity; directory retained.' }
    if (Get-Process -Id $RecordedProcessId -ErrorAction SilentlyContinue) { throw 'Recorded disposable PID still exists; directory retained.' }
    # Inspect OS listeners: an authentication failure is not proof of shutdown.
    $Listeners = @(Get-NetTCPConnection -State Listen -ErrorAction Stop)
    if (@($Listeners | Where-Object { $_.LocalPort -eq $MySqlPort }).Count) { throw 'Disposable port is occupied; directory retained.' }
}

function Confirm-DisposableRemoval {
    if (-not $DisposableDataDir -or -not (Test-Path -LiteralPath $DisposableDataDir)) { return }
    if ($DisposableServer) {
        $DisposableServer.Refresh()
        if (-not $DisposableServer.HasExited) {
        Assert-DisposableServerIdentity
        $Shutdown = Invoke-DisposableMySql -Arguments @('--execute=SHUTDOWN;')
        if ($Shutdown.ExitCode -ne 0) { throw 'Verified disposable SQL shutdown failed; directory retained.' }
        if (-not $DisposableServer.WaitForExit(15000)) { throw 'Disposable process remains active; directory retained.' }
        }
        Assert-DisposableStopped $DisposableServer.Id
    }
    $Expected = "REMOVE-PHASE123-$RunTag"
    $Reply = Read-Host "Disposable MySQL server is stopped. Type $Expected to remove only this workflow's temporary directory: $DisposableDataDir"
    if ($Reply -cne $Expected) {
        $script:CleanupDeclined = $true
        Add-Result "CLEANUP NOT AUTHORIZED; server stopped and disposable directory retained for owner review at $DisposableDataDir"
        return
    }
    $TempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\') + '\'
    $ResolvedData = [IO.Path]::GetFullPath($DisposableDataDir)
    if (-not $ResolvedData.StartsWith($TempRoot, [StringComparison]::OrdinalIgnoreCase) -or
        [IO.Path]::GetFileName($ResolvedData) -cne "RupeeFlow-Phase123-$RunId") {
        throw 'Cleanup guard rejected the disposable MySQL directory path.'
    }
    $Entries = @(Get-Item -LiteralPath $ResolvedData) + @(Get-ChildItem -LiteralPath $ResolvedData -Recurse -Force)
    if (@($Entries | Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint }).Count) { throw 'Cleanup refused a reparse point.' }
    Assert-DisposablePath
    if ($DisposableServer) { Assert-DisposableStopped $DisposableServer.Id }
    Remove-Item -LiteralPath $ResolvedData -Recurse -Force
    Add-Result 'Disposable MySQL server and its synthetic schemas removed after explicit confirmation.'
}

try {
    Set-WorkflowStage 'prerequisites'
    if (-not (Test-Path -LiteralPath $ProjectRoot -PathType Container) -or
        -not (Test-Path -LiteralPath (Join-Path $BackendRoot 'mvnw.cmd') -PathType Leaf)) {
        Stop-Workflow 'Expected RupeeFlow project or Maven wrapper was not found at E:\RupeeFlow.'
    }

    $MysqlCommand = Get-Command mysql.exe -ErrorAction SilentlyContinue
    if (-not $MysqlCommand) { Stop-Workflow 'mysql.exe is not installed or is not on PATH.' }
    $MySqlExe = $MysqlCommand.Source
    $MySqlBinDir = Split-Path -Parent $MySqlExe
    $MySqlServerCandidate = Join-Path $MySqlBinDir 'mysqld.exe'
    if (Test-Path -LiteralPath $MySqlServerCandidate -PathType Leaf) { $MySqlServerExe = $MySqlServerCandidate }
    $DockerCommand = Get-Command docker.exe -ErrorAction SilentlyContinue

    $ClientVersion = Invoke-ChildProcess -FilePath $MySqlExe -Arguments @('--no-defaults', '--version')
    if ($ClientVersion.ExitCode -ne 0 -or $ClientVersion.Output -notmatch '8\.0\.46') {
        Stop-Workflow 'MySQL client version is not the expected 8.0.46.'
    }
    Add-Result 'MySQL client version 8.0.46 verified.'
    if ($MySqlServerExe) { Add-Result 'Local mysqld.exe is available for disposable migration testing.' }
    else { Add-Result 'Local mysqld.exe is unavailable; migration exercise will be reported as blocked.' }
    if ($DockerCommand) { Add-Result 'Docker CLI is installed; this workflow does not contact or use Docker.' }
    else { Add-Result 'Docker CLI is not installed; the workflow checks for local mysqld.exe instead.' }

    $JavaHomeCandidate = $null
    if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        $JavaHomeCandidate = $env:JAVA_HOME
    } else {
        $KnownJava = Join-Path $env:USERPROFILE '.jdks\temurin-21.0.13.1'
        if (Test-Path -LiteralPath (Join-Path $KnownJava 'bin\java.exe')) { $JavaHomeCandidate = $KnownJava }
    }
    if (-not $JavaHomeCandidate) { Stop-Workflow 'A Java 21 installation was not found in JAVA_HOME or the known Temurin 21 location.' }
    $JavaCheck = Invoke-ChildProcess -FilePath (Join-Path $JavaHomeCandidate 'bin\java.exe') -Arguments @('-version')
    if ($JavaCheck.ExitCode -ne 0 -or $JavaCheck.Output -notmatch 'version "21\.') { Stop-Workflow 'Java 21 verification failed.' }
    Add-Result 'Java 21 verified.'

    if (-not $AuthenticationOnly) {
        $Confirmation = Read-Host 'Authorize synthetic verification writes (IntegrationOnly creates a NEW instance and never connects to port 3306). Type RUN-PHASE123-MYSQL' 
        if ($Confirmation -cne 'RUN-PHASE123-MYSQL') { Stop-Workflow 'Owner confirmation was not given; no database writes were performed.' }
    }

    if (-not $IntegrationOnly) {
    $SecureTestPassword = Read-Host 'Enter the rupeeflow_test_user password (input is hidden)' -AsSecureString
    $TestPassword = Convert-SecureStringToPlainText $SecureTestPassword
    $SecureTestPassword.Dispose()
    if ([string]::IsNullOrWhiteSpace($TestPassword)) { Stop-Workflow 'The test account password was blank.' }

    $IdentityCheck = Invoke-TestDatabaseSql "SELECT CONCAT(DATABASE(),'|',CURRENT_USER(),'|',SUBSTRING_INDEX(VERSION(),'-',1),'|',@@port,'|',@@hostname);"
    if ($IdentityCheck.ExitCode -ne 0) { Stop-Workflow (Get-SafeMySqlFailure $IdentityCheck.Output) }
    $IdentityLine = ($IdentityCheck.Output -split "`r?`n" | Where-Object { $_ -match '\|' } | Select-Object -First 1)
    $IdentityParts = @($IdentityLine -split '\|')
    if ($IdentityParts.Count -ne 5 -or $IdentityParts[0] -cne 'rupeeflow_test' -or
        $IdentityParts[1] -cne 'rupeeflow_test_user@localhost' -or $IdentityParts[2] -notmatch '^8\.0\.46' -or
        $IdentityParts[3] -cne '3306' -or $IdentityParts[4] -ine $env:COMPUTERNAME) {
        Stop-Workflow 'Connected MySQL identity did not match localhost:3306, rupeeflow_test, the restricted test account, and MySQL 8.0.46.'
    }
    Add-Result 'Test database host, schema, account, and server version verified.'

    $GrantCheck = Invoke-TestDatabaseSql 'SHOW GRANTS;'
    if ($GrantCheck.ExitCode -ne 0) { Stop-Workflow (Get-SafeMySqlFailure $GrantCheck.Output) }
    $HasSchemaGrant = $false
    foreach ($GrantLine in ($GrantCheck.Output -split "`r?`n")) {
        $Grant = $GrantLine.Trim().ToLowerInvariant()
        if (-not $Grant) { continue }
        $UsageOnly = $Grant -match '^grant\s+usage\s+on\s+\*\.\*\s+to\s+'
        $TestSchemaOnly = $Grant -match '^grant\s+.+\s+on\s+`?rupeeflow_test`?\.\*\s+to\s+'
        if ($TestSchemaOnly) { $HasSchemaGrant = $true }
        if ((-not $UsageOnly -and -not $TestSchemaOnly) -or $Grant.Contains('with grant option')) {
            Stop-Workflow 'The test account has a grant outside rupeeflow_test or can grant privileges.'
        }
    }
    if (-not $HasSchemaGrant) { Stop-Workflow 'The test account has no grant scoped to rupeeflow_test.' }
    Add-Result 'Test account grants are limited to rupeeflow_test.'
    if ($AuthenticationOnly) {
        Add-Result 'Authentication-only verification PASSED. No tests, migration DDL, or database writes executed.'
        return
    }

    }
    $RandomBytes = New-Object byte[] 48
    $RandomGenerator = [Security.Cryptography.RandomNumberGenerator]::Create()
    $RandomGenerator.GetBytes($RandomBytes)
    $JwtTestSecret = [Convert]::ToBase64String($RandomBytes)
    [Array]::Clear($RandomBytes, 0, $RandomBytes.Length)
    $RandomGenerator.Dispose()

    if (-not $MySqlServerExe) {
        $WorkflowBlocked = $true
        Add-Result 'Migration verification BLOCKED: local mysqld.exe 8.0.46 is not installed. No Docker install, image pull, or existing database fallback was attempted.'
    } else {
        $ServerVersion = Invoke-ChildProcess -FilePath $MySqlServerExe -Arguments @('--no-defaults', '--version')
        if ($ServerVersion.ExitCode -ne 0 -or $ServerVersion.Output -notmatch '8\.0\.46') {
            $WorkflowBlocked = $true
            Add-Result 'Migration verification BLOCKED: local mysqld.exe is missing or is not version 8.0.46.'
        } else {
            $CreateConfirmation = Read-Host "A fresh local-only MySQL datadir and synthetic verification schema will be created under the Windows temp directory. Type CREATE-PHASE123-$RunTag to continue"
            if ($CreateConfirmation -cne "CREATE-PHASE123-$RunTag") { Stop-Workflow 'Disposable MySQL creation was not confirmed; migration scripts were not run.' }

            $TempParent = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\')
            $DisposableDataDir = Join-Path $TempParent "RupeeFlow-Phase123-$RunId"
            if (Test-Path -LiteralPath $DisposableDataDir) { Stop-Workflow 'Unique temporary MySQL directory already exists; refusing to reuse it.' }
            New-Item -ItemType Directory -Path $DisposableDataDir | Out-Null
            $DataDirectory = Join-Path $DisposableDataDir 'data'
            $ErrorLog = Join-Path $DisposableDataDir 'mysqld-error.log'
            Set-WorkflowStage 'disposable-initialization'
            $Initialize = Invoke-ChildProcess -FilePath $MySqlServerExe -Arguments @(
                '--no-defaults', '--initialize-insecure', "--basedir=$(Split-Path -Parent $MySqlBinDir)",
                "--datadir=$DataDirectory", "--log-error=$ErrorLog"
            )
            if ($Initialize.ExitCode -ne 0) { Stop-Workflow 'Isolated MySQL datadir initialization failed.' }

            $PortProbe = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
            $PortProbe.Start()
            $MySqlPort = $PortProbe.LocalEndpoint.Port
            if ($MySqlPort -lt 49152 -or $MySqlPort -gt 65535) { $PortProbe.Stop(); Stop-Workflow 'OS selected a port outside the approved disposable range.' }
            $PortProbe.Stop()
            $ServerArguments = @(
                '--no-defaults', "--basedir=`"$(Split-Path -Parent $MySqlBinDir)`"",
                "--datadir=`"$DataDirectory`"", "--port=$MySqlPort", '--bind-address=127.0.0.1',
                '--mysqlx=OFF', "--log-error=`"$ErrorLog`"", '--max-connections=20'
            )
            $ServerArgumentString = ($ServerArguments -join ' ')
            $SavedSensitiveEnvironment = @{}
            foreach ($Entry in Get-ChildItem Env:) {
                if ($Entry.Name -match '(?i)(PASSWORD|PASSWD|SECRET|TOKEN|PRIVATE.?KEY|ACCESS.?KEY|MYSQL_PWD)') {
                    $SavedSensitiveEnvironment[$Entry.Name] = $Entry.Value
                    Remove-Item -LiteralPath ("Env:{0}" -f $Entry.Name)
                }
            }
            try {
                $DisposableServer = Start-Process -FilePath $MySqlServerExe -ArgumentList $ServerArgumentString -WindowStyle Hidden -PassThru
            } finally {
                foreach ($Name in $SavedSensitiveEnvironment.Keys) { Set-Item -LiteralPath ("Env:{0}" -f $Name) -Value $SavedSensitiveEnvironment[$Name] }
                $SavedSensitiveEnvironment.Clear()
            }
            Add-Result "Disposable MySQL server started on loopback port $MySqlPort with a fresh temporary datadir."

            Set-WorkflowStage 'disposable-readiness'
            $Ready = $false
            $LastProbeReason = 'No readiness response received.'
            for ($Attempt = 0; $Attempt -lt 60; $Attempt++) {
                $DisposableServer.Refresh()
                if ($DisposableServer.HasExited) { $LastProbeReason = "Disposable mysqld exited with code $($DisposableServer.ExitCode)."; break }
                try { Assert-DisposableServerIdentity; $Ready = $true; break }
                catch { $LastProbeReason = $_.Exception.Message }
                Start-Sleep -Milliseconds 500
            }
            if (-not $Ready) {
                if (Test-Path -LiteralPath $ErrorLog) {
                    $LogText = Get-Content -LiteralPath $ErrorLog -Raw
                    Add-Result ("Disposable startup log contains ready-for-connections marker: {0}" -f ($LogText -match 'ready for connections'))
                    foreach ($Code in @([regex]::Matches($LogText, '\[ERROR\]\s+\[MY-\d+\]') | ForEach-Object { $_.Value } | Select-Object -Unique)) { Add-Result "Disposable startup error code: $Code" }
                }
                Add-Result "Last readiness diagnostic: $LastProbeReason"
                Stop-Workflow 'Disposable readiness failed; see the last readiness diagnostic and retained startup log.'
            }

            if ($IntegrationOnly) {
                Assert-DisposableServerIdentity
                Set-WorkflowStage 'integration-schema-setup'
                $TestPassword = [Guid]::NewGuid().ToString('N') + [Guid]::NewGuid().ToString('N')
                $SetupSql = "CREATE DATABASE rupeeflow_test CHARACTER SET utf8mb4;`nSOURCE E:/RupeeFlow/rupeeflow_test_schema.sql`nCREATE USER 'rupeeflow_test_user'@'localhost' IDENTIFIED BY '$TestPassword';`nGRANT SELECT,INSERT,UPDATE,DELETE ON rupeeflow_test.* TO 'rupeeflow_test_user'@'localhost';`n"
                $Setup = Invoke-ChildProcess -FilePath $MySqlExe -Arguments @('--no-defaults','--protocol=TCP','--host=127.0.0.1',"--port=$MySqlPort",'--user=root','--batch') -Environment @{ MYSQL_PWD='' } -InputSql $SetupSql
                $SetupSql = $null
                if ($Setup.ExitCode -ne 0) { Stop-Workflow (Get-SafeMySqlFailure $Setup.Output) }
                Add-Result 'Fresh integration schema initialized; restricted test credential generated in memory. Migration checks were not repeated.'
            } else {
            $ExistingSchemas = Invoke-DisposableMySql -Arguments @("--execute=SELECT SCHEMA_NAME FROM information_schema.schemata WHERE SCHEMA_NAME IN ('$DisposableSuccessDb','$DisposableFailureDb');")
            if ($ExistingSchemas.ExitCode -ne 0 -or -not [string]::IsNullOrWhiteSpace($ExistingSchemas.Output.Trim())) {
                Stop-Workflow 'Expected disposable schema names were already present; refusing to reuse them.'
            }
            Assert-DisposableServerIdentity
            $CreateLegacy = Invoke-MigrationFile 'legacy-fixture' (Join-Path $MigrationFixtures '01_create_disposable_legacy_database.sql')
            if ($CreateLegacy.ExitCode -ne 0 -or $CreateLegacy.Output -notmatch [regex]::Escape($DisposableSuccessDb)) {
                Stop-Workflow 'Synthetic legacy schema setup did not complete with the expected schema name.'
            }
            Assert-DisposableServerIdentity
            $Migrate = Invoke-MigrationFile 'positive-migration' $MigrationScript $DisposableSuccessDb
            if ($Migrate.ExitCode -ne 0) { Stop-Workflow 'Migration failed on the isolated synthetic legacy schema.' }
            Assert-DisposableServerIdentity
            $Postflight = Invoke-MigrationFile 'positive-postflight' (Join-Path $MigrationFixtures '02_verify_migrated_database.sql') $DisposableSuccessDb
            if ($Postflight.ExitCode -ne 0) { Stop-Workflow 'Synthetic migration postflight assertions failed.' }
            Add-Result 'Synthetic migration passed: IDs, financial ownership, normalization, composite uniqueness, duplicate rejection, and refresh-session revocation verified.'

            Assert-DisposableServerIdentity
            $CreateFailureFixture = Invoke-MigrationFile 'negative-fixture' (Join-Path $MigrationFixtures '03_create_preflight_failure_database.sql')
            if ($CreateFailureFixture.ExitCode -ne 0 -or $CreateFailureFixture.Output -notmatch [regex]::Escape($DisposableFailureDb)) {
                Stop-Workflow 'Synthetic preflight-rejection schema setup failed.'
            }
            Assert-DisposableServerIdentity
            $ExpectedRejection = Invoke-MigrationFile 'expected-preflight-rejection' $MigrationScript $DisposableFailureDb
            if ($ExpectedRejection.ExitCode -eq 0 -or $ExpectedRejection.Output -notmatch 'duplicate normalized email and role') {
                Stop-Workflow 'Migration did not stop with the expected normalized-duplicate preflight rejection.'
            }
            Assert-DisposableServerIdentity
            $GuardState = Invoke-DisposableMySql -Arguments @(
                "--database=$DisposableFailureDb",
                '--execute=SELECT (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=''users'' AND column_name=''email_normalized''), (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name=''users'' AND index_name=''old_email_unique'' AND non_unique=0);'
            )
            if ($GuardState.ExitCode -ne 0 -or $GuardState.Output.Trim() -cne "0`t1") {
                Stop-Workflow 'Preflight failure did not preserve the legacy schema without adding email_normalized.'
            }
            Add-Result 'Synthetic negative migration passed: duplicate preflight stopped before schema alteration.'
            }
        }
    }
    if ($WorkflowBlocked) { Stop-Workflow 'Disposable migration verification is required before integration tests.' }
    Set-WorkflowStage 'integration-schema-metadata'
    $SchemaCheck = Invoke-TestDatabaseSql "SELECT (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='email_operation_locks'), (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='email_normalized' AND is_nullable='NO'), (SELECT COUNT(*) FROM (SELECT index_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='email_normalized,role') composite_keys), (SELECT COUNT(*) FROM (SELECT index_name FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND non_unique=0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index)='email') legacy_keys);"
    if ($SchemaCheck.ExitCode -ne 0) { Stop-Workflow (Get-SafeMySqlFailure $SchemaCheck.Output) }
    if ($SchemaCheck.Output.Trim() -cne "1`t1`t1`t0") {
        Stop-Workflow 'Integration schema is not Phase 12.3 compatible: required lock table, NOT NULL normalized email, composite unique key, or removal of legacy email uniqueness is missing. Existing rupeeflow_test was not altered. Follow the fresh-instance procedure in the verification README.'
    }
    Add-Result 'Integration schema metadata prerequisites verified before Maven startup.'
    if ($IntegrationOnly) {
        Set-WorkflowStage 'h2-regression'
        $H2Start = Get-Date
        $H2 = Invoke-MysqlIntegrationTests -JavaHome $JavaHomeCandidate -DatabasePassword $TestPassword -JwtSecret $JwtTestSecret -Selector '*Tests'
        $H2Counts = @{ tests=0; failures=0; errors=0; skipped=0 }
        foreach ($ReportFile in Get-ChildItem (Join-Path $BackendRoot 'target/surefire-reports') -Filter 'TEST-*Tests.xml') {
            if ($ReportFile.LastWriteTimeUtc -lt $H2Start.ToUniversalTime().AddSeconds(-2)) { continue }
            [xml]$ReportXml = Get-Content $ReportFile.FullName -Raw
            foreach ($Key in @('tests','failures','errors','skipped')) { $H2Counts[$Key] += [int]$ReportXml.DocumentElement.GetAttribute($Key) }
        }
        Add-Result ("H2 regression: tests={0}, failures={1}, errors={2}, skipped={3}" -f $H2Counts.tests,$H2Counts.failures,$H2Counts.errors,$H2Counts.skipped)
        if ($H2.ExitCode -ne 0 -or $H2Counts.tests -ne 52 -or $H2Counts.failures -ne 0 -or $H2Counts.errors -ne 0 -or $H2Counts.skipped -ne 0) { Stop-Workflow 'H2 regression did not pass; integration tests stopped.' }
    }
    Set-WorkflowStage 'mysql-integration-tests'
    $MavenStart = Get-Date
    $MavenResult = Invoke-MysqlIntegrationTests -JavaHome $JavaHomeCandidate -DatabasePassword $TestPassword -JwtSecret $JwtTestSecret
    $MavenExitCode = $MavenResult.ExitCode
    $MavenResult = $null
    $TestPassword = $null
    $JwtTestSecret = $null
    if ($MavenExitCode -ne 0) { Add-Result "MySQL integration Maven exit code: $MavenExitCode." }

    Set-WorkflowStage 'integration-result-parsing'
    $SurefireStart = $MavenStart.AddSeconds(-2)
    $Suites = @(@(
        (Find-TestSuite 'Phase9MySqlIT' $SurefireStart),
        (Find-TestSuite 'DualAccountMySqlConcurrencyIT' $SurefireStart),
        (Find-TestSuite 'Phase123MigrationMySqlIT' $SurefireStart)
    ) | Where-Object { $_ -ne $null })
    if ($Suites.Count -ne 3) { Stop-Workflow 'One or more guarded MySQL integration test reports are missing.' }
    $TotalTests = ($Suites | Measure-Object -Property Tests -Sum).Sum
    $TotalFailures = ($Suites | Measure-Object -Property Failures -Sum).Sum
    $TotalErrors = ($Suites | Measure-Object -Property Errors -Sum).Sum
    $TotalSkipped = ($Suites | Measure-Object -Property Skipped -Sum).Sum
    foreach ($Suite in $Suites) {
        Add-Result ("{0}: tests={1}, failures={2}, errors={3}, skipped={4}" -f $Suite.Class,$Suite.Tests,$Suite.Failures,$Suite.Errors,$Suite.Skipped)
    }
    Add-Result ("MySQL integration totals: tests={0}, failures={1}, errors={2}, skipped={3}" -f $TotalTests,$TotalFailures,$TotalErrors,$TotalSkipped)
    if ($MavenExitCode -ne 0 -or $TotalTests -ne 19 -or $TotalFailures -ne 0 -or $TotalErrors -ne 0 -or
        $TotalSkipped -ne 0 -or @($Suites | Where-Object { $_.Tests -eq 0 }).Count -gt 0) {
        Stop-Workflow 'Guarded MySQL integration tests did not all pass; see sanitized startup diagnostics.'
    }


} catch {
    $OverallFailure = $true
    Add-Result ('STOPPED: ' + (Get-SafeWorkflowError $_))
    Write-Host 'Verification stopped safely. Sensitive values and raw command output were not printed.' -ForegroundColor Red
} finally {
    $TestPassword = $null
    $JwtTestSecret = $null
    # A cleanup prompt or interrupted session must not erase the test outcome.
    try { Write-VerificationReport $(if ($OverallFailure) { 'FAILED OR STOPPED; CLEANUP PENDING' } else { 'CHECKS COMPLETED; CLEANUP PENDING' }) }
    catch { Add-Result ('Pre-cleanup report write failed: ' + (Get-SafeWorkflowError $_)) }
    if ($DisposableDataDir -and (Test-Path -LiteralPath $DisposableDataDir)) {
        Set-WorkflowStage 'disposable-cleanup'
        try { Confirm-DisposableRemoval }
        catch { $OverallFailure = $true; Add-Result ('Cleanup failed; directory retained: ' + (Get-SafeWorkflowError $_)) }
    }
    try {
        Set-WorkflowStage 'report-writing'
        Write-VerificationReport $(if ($OverallFailure) { 'FAILED OR STOPPED' } elseif ($WorkflowBlocked) { 'BLOCKED' } elseif ($CleanupDeclined) { 'CHECKS COMPLETED; CLEANUP LEFT FOR OWNER' } else { 'COMPLETED' })
        Write-Host "Report: $ReportPath"
        if ($OverallFailure) { Write-Host 'Result: FAILED OR STOPPED' -ForegroundColor Red; exit 1 }
        if ($WorkflowBlocked) { Write-Host 'Result: migration verification blocked by a missing or incompatible local MySQL Server prerequisite.' -ForegroundColor Yellow; exit 2 }
        if ($CleanupDeclined) { Write-Host 'Result: verification completed; disposable data retained by owner choice.'; exit 2 }
        Write-Host 'Result: completed' -ForegroundColor Green
    } catch {
        Write-Host ('Report write failed: ' + (Get-SafeWorkflowError $_)) -ForegroundColor Red
        Write-Host ("Incremental diagnostic journal: $DiagnosticPath")
        $Results | ForEach-Object { Write-Host $_ }
        exit 1
    }
}



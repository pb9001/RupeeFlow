# Shared by the local migration and cleanup scripts. Loading these definitions
# never prompts, launches a process, or runs either workflow.
$BackendRoot = Split-Path $PSScriptRoot -Parent
# MySQL 8.0 lacks --no-login-paths. Point its login-file lookup at an absent,
# unique path; explicit TCP host/port/user/database still pin every client call.
$NoLoginFile = Join-Path ([IO.Path]::GetTempPath()) ('rupeeflow-no-login-' + [guid]::NewGuid() + '.cnf')
# Import only the already reviewed process/credential helpers, not workflow code.
$tokens = $null; $parseErrors = $null
$ast = [System.Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot 'verify-phase123-mysql.ps1'), [ref]$tokens, [ref]$parseErrors)
if ($parseErrors.Count) { throw 'Existing helper script does not parse.' }
foreach ($name in @('Quote-WindowsArgument','Invoke-ChildProcess','Convert-SecureStringToPlainText','Get-SafeWorkflowError')) {
    $node = $ast.Find({ param($n) $n -is [System.Management.Automation.Language.FunctionDefinitionAst] -and $n.Name -eq $name }, $true)
    if (-not $node) { throw 'Required reviewed helper is missing.' }
    . ([scriptblock]::Create($node.Extent.Text))
}

function Require([bool]$Condition, [string]$Reason) {
    if (-not $Condition) {
        $failure = [InvalidOperationException]::new($Reason)
        $failure.Data['RupeeFlowSafe'] = $true
        throw $failure
    }
}
function Get-LocalFailure([System.Management.Automation.ErrorRecord]$Record) {
    # Reuse Phase 12.3's allowlisted error ID/type/line diagnostic, not raw errors.
    $detail = Get-SafeWorkflowError $Record
    $detail += "; identityStep=$script:IdentityStep"
    if ($Record.Exception.Data['RupeeFlowSafe'] -eq $true) { $detail += '; ' + $Record.Exception.Message }
    elseif ($Record.Exception -is [UnauthorizedAccessException] -or $Record.CategoryInfo.Category -eq 'PermissionDenied') {
        $detail += '; Windows access denied. Use a terminal permitted to read auto.cnf and inspect the MySQL process; do not weaken identity checks.'
    } elseif ($Record.CategoryInfo.Category -eq 'ObjectNotFound') {
        $detail += '; Required local file, tool, or process was not found. Check the named stage and installed MySQL paths.'
    } else { $detail += '; Raw exception text withheld. Use the stage, identity step and script line to investigate.' }
    $detail
}
function Confirm-Exact([string]$Prompt, [string]$Token) {
    Require ((Read-Host "$Prompt`nType $Token") -ceq $Token) 'Approval not given; stopped.'
}

function Invoke-Sql([string]$Sql, [switch]$Clone, [switch]$NoDatabase, [switch]$AsRows) {
    $port = 3306; $password = $script:Password
    if ($Clone) { $port = $script:ClonePort; $password = $script:ClonePassword; Require ($port -ge 49152 -and $port -le 65535) 'Invalid rehearsal port.' }
    Require (-not (Test-Path -LiteralPath $script:NoLoginFile)) 'Unexpected login-file override exists.'
    $arguments = @('--no-defaults','--protocol=TCP','--host=127.0.0.1',"--port=$port",'--user=root','--connect-timeout=5','--batch','--skip-column-names','--default-character-set=utf8mb4')
    if (-not $NoDatabase) { $arguments += '--database=rupeeflow' }
    $result = Invoke-ChildProcess -FilePath $script:Mysql -Arguments $arguments -Environment @{ MYSQL_PWD=$password; MYSQL_TEST_LOGIN_FILE=$script:NoLoginFile } -InputSql ("SET SESSION time_zone='+00:00'; SET SESSION lock_wait_timeout=15; SET SESSION innodb_lock_wait_timeout=15;`n" + $Sql)
    if ($result.ExitCode -ne 0) {
        # Only allowlisted metadata may leave this function, never the client's message.
        $errorInfo = [regex]::Match($result.Output, '(?m)^ERROR\s+([0-9]{3,5})(?:\s+\(([A-Z0-9]{5})\))?')
        $code = if ($errorInfo.Success) { $errorInfo.Groups[1].Value } else { 'unknown' }
        $state = if ($errorInfo.Groups[2].Success) { $errorInfo.Groups[2].Value } else { 'unknown' }
        $hint = switch ($code) {
            '1045' { 'Authentication rejected; compare the explicit root/TCP endpoint with the successful CLI invocation. No password reset is implied.' }
            '2003' { 'Cannot connect to the selected loopback endpoint; check the local service/port.' }
            '1644' { 'A migration guard rejected the schema or data; do not rerun blindly.' }
            default { 'Inspect the selected stage privately; do not blindly rerun.' }
        }
        Require $false "MySQL failed (exit=$($result.ExitCode); mysql_error=$code; sqlstate=$state). $hint"
    }
    if ($AsRows) {
        # Preserve empty tab fields and avoid scalar unrolling in Windows PowerShell 5.1.
        $rows = @($result.Output -split '\r?\n' | Where-Object { $_ -ne '' })
        return ,$rows
    }
    $result.Output.Trim()
}
function Read-Identity([switch]$Clone) {
    $script:IdentityStep='mysql-query'
    $output = Invoke-Sql "SELECT CONCAT('RF123_ID|',@@server_uuid,'|',@@port,'|',HEX(@@datadir),'|',CURRENT_USER(),'|',VERSION());" -Clone:$Clone -NoDatabase
    $script:IdentityStep='parse-response'
    # The reviewed launcher combines stdout/stderr. Accept exactly one framed
    # identity row, never treat warnings as fields or use MatchCollection.Value.
    $rows = @([regex]::Matches([string]$output,'(?m)^RF123_ID\|[^\r\n]*') | ForEach-Object { $_.Value })
    Require ($rows.Count -eq 1) 'Expected exactly one identity row; response missing or ambiguous (raw output withheld).'
    $parts = @($rows[0] -split '\|')
    Require ($parts.Count -eq 6) 'Malformed identity field count (raw output withheld).'
    $uuid=[guid]::Empty; $identityPort=0
    Require ([guid]::TryParseExact($parts[1],'D',[ref]$uuid)) 'Invalid identity UUID.'
    Require ([int]::TryParse($parts[2],[ref]$identityPort) -and $identityPort -gt 0 -and $identityPort -le 65535) 'Invalid identity port.'
    Require ($parts[3] -match '^(?:[A-Fa-f0-9]{2})+$') 'Invalid identity datadir hex encoding.'
    $script:IdentityStep='decode-datadir'
    $bytes = New-Object byte[] ($parts[3].Length / 2)
    for ($i=0; $i -lt $bytes.Length; $i++) { $bytes[$i] = [Convert]::ToByte($parts[3].Substring($i*2,2),16) }
    $decoded = [Text.UTF8Encoding]::new($false,$true).GetString($bytes).Replace('/','\')
    Require ($decoded -match '^[A-Za-z]:\\' -and $decoded -notmatch '[\x00-\x1f]') 'Identity datadir must be an absolute local Windows path.'
    [pscustomobject]@{ Uuid=$parts[1]; Port=$identityPort; DataDir=[IO.Path]::GetFullPath($decoded).TrimEnd('\'); Account=$parts[4]; Version=$parts[5] }
}
function Assert-Identity($Identity, [switch]$Clone) {
    $actual = Read-Identity -Clone:$Clone
    $script:IdentityStep='compare-server'
    Require ($actual.Uuid -ceq $Identity.Uuid -and $actual.Port -eq $Identity.Port -and $actual.DataDir -ieq $Identity.DataDir -and $actual.Account -ceq 'root@localhost' -and $actual.Version -ceq $Identity.Version) 'Server identity changed; stopped.'
    $script:IdentityStep='read-auto-cnf'
    $onDisk = Get-Content -LiteralPath (Join-Path $actual.DataDir 'auto.cnf') -Raw
    Require ($onDisk -match ('(?m)^server-uuid=' + [regex]::Escape($actual.Uuid) + '\s*$')) 'SQL identity differs from local on-disk UUID.'
    $script:IdentityStep='inspect-listener'
    $listeners = @(Get-NetTCPConnection -State Listen -ErrorAction Stop | Where-Object { $_.LocalPort -eq $actual.Port })
    Require ($listeners.Count -gt 0) 'No local MySQL listener; tunnels and remote targets are not supported.'
    foreach ($listener in $listeners) {
        $script:IdentityStep='inspect-process'
        $process = Get-Process -Id $listener.OwningProcess
        Require (-not [string]::IsNullOrWhiteSpace($process.Path)) 'MySQL process executable path is unavailable. Use a Windows terminal with process-inspection permission; do not bypass this check.'
        Require ($process.Path -ieq $script:Mysqld) 'Listener is not the expected local mysqld binary.'
        if ($Clone) {
            # mysqld.exe may launch a worker that owns the socket. Validate that
            # child by its own command line and listener, rather than trusting
            # the launcher PID. The approved datadir and port remain exact.
            $cim = Get-CimInstance Win32_Process -Filter "ProcessId=$($process.Id)" -ErrorAction Stop
            $commandLine = [string]$cim.CommandLine
            $approvedDataDir = [regex]::Escape(([IO.Path]::GetFullPath($CloneData)).TrimEnd('\'))
            $approvedPort = [regex]::Escape([string]$ClonePort)
            Require ($commandLine -match '(?i)(?:^|\s)--datadir(?:=|\s+)["'']?' + $approvedDataDir + '(?:["'']|\s|$)') 'Rehearsal process datadir is not the approved path.'
            Require ($commandLine -match '(?i)(?:^|\s)--port(?:=|\s+)' + $approvedPort + '(?:\s|$)') 'Rehearsal process port is not the approved port.'
            Require ($commandLine -match '(?i)(?:^|\s)--bind-address(?:=|\s+)["'']?127\.0\.0\.1(?:["'']|\s|$)') 'Rehearsal listener is not bound to loopback.'
        }
    }
    $script:IdentityStep='verified'
}
function Assert-Quiet {
    Require (@(Get-NetTCPConnection -State Listen -LocalPort 8080 -ErrorAction SilentlyContinue).Count -eq 0) 'Stop the local backend on port 8080 first.'
    # root sees all sessions. Owner must also stop writers that connect intermittently.
    Require ((Invoke-Sql "SELECT COUNT(*) FROM information_schema.processlist WHERE ID<>CONNECTION_ID() AND (DB='rupeeflow' OR USER='rupeeflow_user');") -ceq '0') 'Other application/database sessions remain; stop all writers.'
}

function Initialize-LocalMySqlClient {
    $script:Mysql = (Get-Command mysql.exe -CommandType Application -ErrorAction Stop).Source
    $script:Mysqld = Join-Path (Split-Path $script:Mysql -Parent) 'mysqld.exe'
}

function Connect-LocalMySql([string]$ExpectedServerUuid, [string]$ExpectedDataDirectory) {
    $secret = Read-Host 'Local MySQL root password (hidden)' -AsSecureString
    try {
        Require ($null -ne $secret -and $secret.Length -gt 0) 'No password entered. Connection cancelled.'
        $script:Password = Convert-SecureStringToPlainText $secret
    } finally {
        if ($null -ne $secret) { $secret.Dispose() }
    }
    $identity = Read-Identity
    Require ($identity.Port -eq 3306 -and $identity.Version -ceq '8.0.46') 'Expected local MySQL 8.0.46 on port 3306.'
    Require ($identity.Account -ceq 'root@localhost') 'Unexpected authenticated MySQL account.'
    Require ($identity.Uuid -ceq $ExpectedServerUuid) 'Local server UUID mismatch.'
    Require ($identity.DataDir -ieq [IO.Path]::GetFullPath($ExpectedDataDirectory).TrimEnd('\')) 'Local datadir mismatch.'
    Assert-Identity $identity
    return $identity
}

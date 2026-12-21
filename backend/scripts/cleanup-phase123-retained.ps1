[CmdletBinding()]
param([switch]$InspectOnly)
Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
$BackendRoot='E:\RupeeFlow\backend'
$MySqlExe=(Get-Command mysql.exe -ErrorAction Stop).Source
$tokens=$null; $errors=$null
$ast=[System.Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot 'verify-phase123-mysql.ps1'),[ref]$tokens,[ref]$errors)
if($errors.Count){throw 'Verification helper syntax invalid'}
foreach($name in @('Quote-WindowsArgument','Invoke-ChildProcess','Invoke-DisposableMySql','Assert-DisposableServerIdentity','Get-SafeMySqlFailure','Assert-DisposablePath','Assert-DisposableStopped')) {
    $definition=$ast.Find({param($node) $node -is [System.Management.Automation.Language.FunctionDefinitionAst] -and $node.Name -eq $name},$true)
    if(-not $definition){throw "Missing helper: $name"}
    . ([scriptblock]::Create($definition.Extent.Text))
}
$tempRoot=[IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\')
$failed=$false
# Previously reviewed synthetic runs only. Never discover additional deletion targets.
foreach($RunId in @('0f69d0fb-5821-4f64-96fe-966f8ac528d6','44ddd803-c7ad-4c5f-a0dd-55fe017b2cf4','8fd10806-db96-4d32-9aea-fb24bdd3afcb')) {
    try {
        $DisposableDataDir=Join-Path $tempRoot "RupeeFlow-Phase123-$RunId"
        if(-not(Test-Path -LiteralPath $DisposableDataDir)){continue}
        Assert-DisposablePath
        $log=Get-Content -LiteralPath (Join-Path $DisposableDataDir 'mysqld-error.log') -Raw
        $ports=[regex]::Matches($log,"ready for connections[^\r\n]*Version: '8\.0\.46'[^\r\n]*port: (\d+)")
        $processes=[regex]::Matches($log,'mysqld 8\.0\.46\) starting as process (\d+)')
        if(-not $ports.Count -or -not $processes.Count){throw 'Missing retained instance identity records.'}
        $MySqlPort=[int]$ports[$ports.Count-1].Groups[1].Value
        $recordedId=[int]$processes[$processes.Count-1].Groups[1].Value
        if($MySqlPort -lt 49152 -or $MySqlPort -gt 65535){throw 'Retained port guard failed'}
        $auto=Get-Content -LiteralPath (Join-Path $DisposableDataDir 'data\auto.cnf') -Raw
        if($auto -notmatch '(?m)^server-uuid=[0-9a-fA-F-]{36}\s*$'){throw 'Missing on-disk UUID.'}
        $pidFiles=@(Get-ChildItem -LiteralPath (Join-Path $DisposableDataDir data) -Filter '*.pid')
        foreach($pidFile in $pidFiles) {
            if((Get-Content -LiteralPath $pidFile.FullName -Raw).Trim() -cne [string]$recordedId){throw 'PID file and startup record disagree.'}
        }
        $process=Get-Process -Id $recordedId -ErrorAction SilentlyContinue
        if($process) {
            $listeners=@(Get-NetTCPConnection -State Listen -ErrorAction Stop | Where-Object { $_.LocalPort -eq $MySqlPort })
            if($process.ProcessName -ine 'mysqld' -or $listeners.Count -ne 1 -or $listeners[0].OwningProcess -ne $recordedId -or $listeners[0].LocalAddress -cne '127.0.0.1'){throw 'Live PID/listener identity mismatch.'}
            Assert-DisposableServerIdentity
        } else { Assert-DisposableStopped $recordedId }
        Write-Host "Verified run $RunId; port=$MySqlPort; recorded PID=$recordedId; running=$([bool]$process); datadir=$DisposableDataDir\data"
        if($InspectOnly){continue}
        if((Read-Host "Type REMOVE-$RunId to shut down and delete ONLY this run") -cne "REMOVE-$RunId"){continue}
        Assert-DisposablePath
        if($process) {
            Assert-DisposableServerIdentity
            $result=Invoke-DisposableMySql -Arguments @('--execute=SHUTDOWN;')
            if($result.ExitCode -ne 0){throw 'Disposable shutdown failed; no files removed'}
            if(-not $process.WaitForExit(15000)){throw 'Disposable process did not exit.'}
        }
        Assert-DisposableStopped $recordedId
        Assert-DisposablePath
        Remove-Item -LiteralPath $DisposableDataDir -Recurse -Force
        Write-Host "Removed verified synthetic run $RunId."
    } catch {
        $failed=$true
        Write-Warning "Run $RunId retained: $($_.Exception.Message)"
    }
}
if($failed){exit 1}

# Read-only helper regression tests: no server creation, shutdown, or deletion.
Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
$BackendRoot=Split-Path $PSScriptRoot -Parent
$tokens=$null; $errors=$null
$ast=[System.Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot 'verify-phase123-mysql.ps1'),[ref]$tokens,[ref]$errors)
if($errors.Count){throw 'Parser errors'}
foreach($name in @('Quote-WindowsArgument','Invoke-ChildProcess','Invoke-DisposableMySql','Get-SafeMySqlFailure','Assert-DisposableStopped')) {
 $node=$ast.Find({param($n) $n -is [System.Management.Automation.Language.FunctionDefinitionAst] -and $n.Name -eq $name},$true)
 . ([scriptblock]::Create($node.Extent.Text))
}
function Assert($condition,$message) { if(-not $condition){throw $message} }
$MySqlExe=(Get-Command mysql.exe).Source
$MySqlPort=52278
# A real client call to an already-stopped disposable endpoint, never 3306.
$result=Invoke-DisposableMySql -Arguments @('--execute=SELECT 1;')
Assert ($result.ExitCode -ne 0 -and $result.Output -match '52278') 'Client did not use selected disposable port'
Assert ((Get-SafeMySqlFailure $result.Output) -notmatch '3306') 'Misleading hardcoded diagnostic'
$MySqlPort=$null
$rejected=$false
try { Invoke-DisposableMySql -Arguments @('--execute=SELECT 1;') } catch { $rejected=$true }
Assert $rejected 'Missing port was accepted'
$MySqlPort=3306
$rejected=$false
try { Invoke-DisposableMySql -Arguments @('--execute=SELECT 1;') } catch { $rejected=$true }
Assert $rejected 'Primary port was accepted'
# Exercise Windows argv escaping through an actual child process.
$value='C:\a b\'
$encoded=[Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes('[Console]::Write($args[0])'))
# Use a temporary script inside target because -EncodedCommand does not accept script arguments.
$probe=Join-Path $BackendRoot 'target\phase123-argv-probe.ps1'
Set-Content -LiteralPath $probe -Value '[Console]::Write($args[0])'
try {
 $result=Invoke-ChildProcess -FilePath (Join-Path $PSHOME 'powershell.exe') -Arguments @('-NoProfile','-File',$probe,$value)
 Assert ($result.ExitCode -eq 0 -and $result.Output -ceq $value) 'Trailing backslash argv regression'
} finally { Remove-Item -LiteralPath $probe }
# Occupied port and existing PID must both fail closed, independently.
$MySqlPort=52278
function Get-NetTCPConnection { [pscustomobject]@{LocalPort=52278} }
function Get-Process { $null }
$rejected=$false
try { Assert-DisposableStopped 14616 } catch { $rejected=$true }
Assert $rejected 'Occupied port accepted as stopped'
function Get-NetTCPConnection { @() }
function Get-Process { [pscustomobject]@{Id=14616} }
$rejected=$false
try { Assert-DisposableStopped 14616 } catch { $rejected=$true }
Assert $rejected 'Existing PID accepted as stopped'
function Get-Process { $null }
Assert-DisposableStopped 14616
Write-Host 'PASS: explicit port, diagnostic, invalid-port rejection, Windows argv, occupied-port/PID guards, stopped-instance handling.'

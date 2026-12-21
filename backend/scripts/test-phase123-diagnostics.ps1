# Credential-safe diagnostics and StrictMode report parsing regressions.
Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
$tokens=$null; $errors=$null
$ast=[System.Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot 'verify-phase123-mysql.ps1'),[ref]$tokens,[ref]$errors)
if($errors.Count){throw 'Parser errors'}
foreach($name in @('Add-Result','Find-TestSuite','Get-SafeWorkflowError','Set-WorkflowStage','Write-VerificationReport')) {
 $node=$ast.Find({param($n) $n -is [System.Management.Automation.Language.FunctionDefinitionAst] -and $n.Name -eq $name},$true)
 . ([scriptblock]::Create($node.Extent.Text))
}
function Assert($condition,$message) { if(-not $condition){throw $message} }
$BackendRoot=Join-Path (Split-Path $PSScriptRoot -Parent) ('target\diagnostic-test-'+[Guid]::NewGuid().ToString('N'))
$Reports=Join-Path $BackendRoot 'target\surefire-reports'
$DiagnosticPath=Join-Path $BackendRoot 'journal.txt'
$Results=[System.Collections.Generic.List[string]]::new()
$Stage='diagnostic-regression'
New-Item -ItemType Directory -Path $Reports -Force | Out-Null
try {
 $file=Join-Path $Reports 'TEST-com.rupeeflow.backend.Probe.xml'
 $started=(Get-Date).AddSeconds(-5)
 # No matches previously threw PropertyNotFoundStrict.
 Set-Content $file '<testsuite tests="1" failures="0" errors="0" skipped="0"><testcase name="pass"/></testsuite>'
 $suite=Find-TestSuite 'Probe' $started
 Assert ($suite.Tests -eq 1 -and $suite.Errors -eq 0) 'Empty diagnostic matches broke parsing'
 Set-Content $file @'
<testsuite tests="1" failures="0" errors="1" skipped="0"><testcase name="fail"><error>Caused by: org.springframework.beans.factory.NoSuchBeanDefinitionException: No qualifying bean of type 'org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration' available. password=TEST_SECRET_SENTINEL</error></testcase></testsuite>
'@
 $suite=Find-TestSuite 'Probe' $started
 Assert ($suite.Errors -eq 1) 'Failure count lost'
 $journal=Get-Content $DiagnosticPath -Raw
 Assert ($journal -match 'missing Spring bean .*AuthenticationConfiguration') 'Actionable bean diagnosis missing'
 Assert ($journal -notmatch 'TEST_SECRET_SENTINEL') 'Raw exception leaked into diagnostic journal'
 try { throw 'password=TEST_SECRET_SENTINEL' } catch { $safe=Get-SafeWorkflowError $_ }
 Assert ($safe -notmatch 'TEST_SECRET_SENTINEL' -and $safe -match 'stage=diagnostic-regression') 'Unsafe generic error metadata'
 $Results.Clear()
 Set-Content $file '<testsuite tests="1" failures="0" errors="1" skipped="0"><testcase><error>Schema validation: missing table [one] Schema validation: missing column [two]</error></testcase></testsuite>'
 $suite=Find-TestSuite 'Probe' $started
 Assert (@($Results | Where-Object { $_ -match 'startup cause: Schema validation' }).Count -eq 2) 'Schema diagnostics lost'
 Assert ($null -eq (Find-TestSuite 'Missing' $started)) 'Missing report accepted'
 Assert ($null -eq (Find-TestSuite 'Probe' (Get-Date).AddDays(1))) 'Stale report accepted'
 $RunId=[Guid]::NewGuid().ToString()
 $ProjectRoot='E:\RupeeFlow'
 $ReportPath=Join-Path $BackendRoot 'summary.txt'
 Write-VerificationReport 'FAILED OR STOPPED; CLEANUP PENDING'
 Assert ((Get-Content $ReportPath -Raw) -match 'CLEANUP PENDING') 'Pre-cleanup checkpoint missing'
 Write-VerificationReport 'COMPLETED'
 Assert ((Get-Content $ReportPath -Raw) -match 'Overall: COMPLETED') 'Final report missing'
 $ReportPath=$BackendRoot # A directory is not a valid report file.
 $failed=$false
 try { Write-VerificationReport 'FAILED OR STOPPED' } catch { $failed=$true; $safe=Get-SafeWorkflowError $_ }
 Assert $failed 'Report write failure not surfaced'
 Assert (Test-Path (Join-Path (Split-Path $ReportPath -Parent) "phase123-$RunId.txt")) 'Per-run report not preserved when summary fails'
 Remove-Item -LiteralPath (Join-Path (Split-Path $ReportPath -Parent) "phase123-$RunId.txt")
 Write-Host 'PASS: empty/multiple matches, failed/passing/missing/stale suites, actionable Spring cause, secret-safe errors and incremental journal.'
} finally {
 $resolved=[IO.Path]::GetFullPath($BackendRoot)
 $parent=[IO.Path]::GetFullPath((Join-Path (Split-Path $PSScriptRoot -Parent) 'target'))
 if([IO.Path]::GetDirectoryName($resolved) -ine $parent -or [IO.Path]::GetFileName($resolved) -notmatch '^diagnostic-test-[0-9a-f]{32}$'){throw 'Test cleanup path rejected'}
 Remove-Item -LiteralPath $resolved -Recurse -Force
}

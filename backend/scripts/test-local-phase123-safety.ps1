# Offline tests of the NEW local wrapper only. No database/client/server is started.
Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'local-phase123-mysql.ps1')
$tokens=$null; $errors=$null
$ast=[System.Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot 'migrate-local-phase123.ps1'),[ref]$tokens,[ref]$errors)
if($errors.Count){throw 'Wrapper parse failed'}
foreach($name in @('Hash-Text','Assert-Compatible','Get-RowSnapshot','Assert-Legacy')) {
    $node=$ast.Find({param($n) $n -is [System.Management.Automation.Language.FunctionDefinitionAst] -and $n.Name -eq $name},$true)
    . ([scriptblock]::Create($node.Extent.Text))
}
function Assert($ok,$message){if(-not $ok){throw $message}}
function Rejects([scriptblock]$run){$rejected=$false;try{& $run}catch{$rejected=$true};Assert $rejected 'Expected rejection'}
$script:Answer='wrong'
function Read-Host { param($Prompt) $script:Answer }
Rejects {Confirm-Exact 'test' 'MIGRATE-LOCAL-UUID'}
$script:Answer='migrate-local-uuid'; Rejects {Confirm-Exact 'test' 'MIGRATE-LOCAL-UUID'}
$script:Answer='MIGRATE-LOCAL-UUID'; Confirm-Exact 'test' 'MIGRATE-LOCAL-UUID'

$Mysql='never-executed'; $Password='synthetic-secret'; $ClonePassword='synthetic-clone'; $ClonePort=52001
$NoLoginFile=Join-Path $PSScriptRoot ('absent-' + [guid]::NewGuid() + '.cnf')
$script:NativeResult=[pscustomobject]@{ExitCode=0;Output='1'}
function Invoke-ChildProcess {
    param($FilePath,$Arguments,$Environment,$InputSql)
    $script:LastArgs=$Arguments; $script:LastEnvironment=$Environment; $script:LastSql=$InputSql
    $script:NativeResult
}
$null=Invoke-Sql 'SELECT 1;'
Assert (($LastArgs -contains '--host=127.0.0.1') -and ($LastArgs -contains '--port=3306') -and ($LastArgs -contains '--database=rupeeflow')) 'Target not pinned'
Assert ($LastEnvironment.MYSQL_TEST_LOGIN_FILE -ceq $NoLoginFile -and ($LastArgs -notcontains '--force') -and (($LastArgs -join ' ') -notmatch 'synthetic-secret|rupeeflow_test')) 'Unsafe arguments'
Assert ($LastEnvironment.MYSQL_PWD -ceq 'synthetic-secret') 'Credential transport'
$null=Invoke-Sql 'SELECT 1;' -Clone -NoDatabase
Assert (($LastArgs -contains '--port=52001') -and ($LastArgs -notcontains '--database=rupeeflow') -and $LastEnvironment.MYSQL_PWD -ceq 'synthetic-clone') 'Clone isolation'
$ClonePort=3306; Rejects {Invoke-Sql 'SELECT 1;' -Clone}; $ClonePort=52001
$script:NativeResult=[pscustomobject]@{ExitCode=1;Output='ERROR 1644 synthetic-secret private-row'}
try {Invoke-Sql 'SELECT 1;';throw 'Failure not propagated'} catch {Assert ($_.Exception.Message -match '1644' -and $_.Exception.Message -notmatch 'synthetic-secret|private-row') 'Unsafe failure output'}

$script:Response='1'; $script:SqlCalls=@()
function Invoke-Sql {param($Sql,[switch]$Clone,[switch]$NoDatabase) $script:SqlCalls+=$Sql; $script:Response}
Assert-Compatible
$script:Response='0'; Rejects {Assert-Compatible}
Assert (($SqlCalls[0] -match 'email_operation_locks') -and ($SqlCalls[0] -match 'datetime_precision=6') -and ($SqlCalls[0] -match 'revoked_at IS NULL')) 'Missing compatibility checks'
$Columns=[ordered]@{users=@('id','email','password_hash','updated_at');refresh_tokens=@('id','user_id','revoked_at');transactions=@('id','user_id','amount')}
$script:SqlCalls=@(); $null=Get-RowSnapshot -AfterMigration
Assert ($SqlCalls[0] -match 'password_hash' -and $SqlCalls[0] -notmatch 'updated_at') 'Account preservation projection'
Assert ($SqlCalls[1] -match 'user_id' -and $SqlCalls[1] -notmatch 'revoked_at') 'Session preservation projection'
Assert ($SqlCalls[2] -match 'id.*,.*user_id.*,.*amount') 'Financial preservation projection'
$script:SqlCalls=@(); $null=Get-RowSnapshot
Assert ($SqlCalls[0] -match 'updated_at' -and $SqlCalls[1] -match 'revoked_at') 'Restore must compare all legacy fields'

$script:RejectSql=$null
$schema=Get-Content -LiteralPath (Join-Path (Split-Path $BackendRoot -Parent) 'rupeeflow_schema.sql') -Raw
$tableList=(@([regex]::Matches($schema,'(?im)^CREATE TABLE ([a-z_]+)') | ForEach-Object {$_.Groups[1].Value} | Where-Object {$_ -ne 'email_operation_locks'} | Sort-Object) -join "`n")
function Invoke-Sql {
    param($Sql,[switch]$Clone,[switch]$NoDatabase)
    if($Sql -like 'SELECT table_name*'){return $tableList}
    if($script:RejectSql -and $Sql -match $script:RejectSql){return '1'}
    '0'
}
Assert-Legacy
foreach($pattern in @('replication_connection','@@read_only','trigger_schema','referenced_table_schema','email_normalized','revoked_at','REGEXP','role NOT IN','HAVING COUNT','MAX\(non_unique\)')) {
    $script:RejectSql=$pattern; Rejects {Assert-Legacy}
}
$script:RejectSql=$null; $tableList='users'; Rejects {Assert-Legacy}
function Get-NetTCPConnection {param($State,$LocalPort,$ErrorAction) [pscustomobject]@{OwningProcess=1}}
Rejects {Assert-Quiet}
function Read-Identity {param([switch]$Clone) [pscustomobject]@{Uuid='wrong';Port=3306;DataDir='C:\wrong';Account='root@localhost';Version='8.0.46'}}
Rejects {Assert-Identity ([pscustomobject]@{Uuid='expected';Port=3306;DataDir='C:\expected';Version='8.0.46'})}
Write-Host 'PASS: offline approval, endpoint isolation, credential redaction, preflight rejection, schema compatibility and row-preservation guards. No database connections or regression tests.'

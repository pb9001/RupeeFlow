# Offline regression for the interrupted identity fix. Never launches MySQL.
Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'local-phase123-mysql.ps1')
function Assert($condition,$message) { if (-not $condition) { throw $message } }
function Invoke-Sql { param($Sql,[switch]$Clone,[switch]$NoDatabase)
    Assert $NoDatabase 'Identity must not depend on application schema'
    $script:Response
}
$Stage='identity'; $IdentityStep='not-started'
$valid='RF123_ID|11111111-1111-1111-1111-111111111111|3306|433A2F4D7953514C2F446174612F|root@localhost|8.0.46'
foreach ($response in @($valid, "warning: TEST_SECRET_SENTINEL`r`n$valid`r`nwarning: TEST_SECRET_SENTINEL")) {
    $script:Response=$response
    $identity=Read-Identity
    Assert ($identity.Port -eq 3306 -and $identity.DataDir -ceq 'C:\MySQL\Data' -and $identity.Account -ceq 'root@localhost') 'Identity decoding failed'
}
foreach ($response in @('', 'TEST_SECRET_SENTINEL', "$valid`n$valid", ($valid -replace '11111111-1111-1111-1111-111111111111','bad'), ($valid -replace '\|3306\|','|70000|'), ($valid -replace '433A2F4D7953514C2F446174612F','GG'), ($valid -replace '\|8.0.46$',''))) {
    $script:Response=$response; $rejected=$false
    try { $null=Read-Identity } catch {
        $rejected=$true; $safe=Get-LocalFailure $_
        Assert ($safe -match 'identityStep=parse-response' -and $safe -notmatch 'TEST_SECRET_SENTINEL|RF123_ID') 'Unsafe or missing identity diagnostic'
    }
    Assert $rejected 'Malformed or ambiguous identity accepted'
}
try { throw 'TEST_SECRET_SENTINEL' } catch { $safe=Get-LocalFailure $_ }
Assert ($safe -match 'stage=identity.*scriptLine=.*identityStep=' -and $safe -notmatch 'TEST_SECRET_SENTINEL') 'Unexpected exception leaked'
Write-Host 'PASS: framed identity, warning isolation, datadir decoding, malformed/ambiguous response rejection and sanitized diagnostics. No database connections.'

[CmdletBinding()]
param()
Set-StrictMode -Version Latest
$ErrorActionPreference='Stop'
$rootDir=Split-Path $PSScriptRoot -Parent
$tmp=Join-Path ([IO.Path]::GetTempPath()) ('rupeeflow-admin-reset-'+[guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $tmp | Out-Null
$rootText=$null; $newText=$null; $hash=$null
function New-LocalAdminHash([string]$ClassPath, [string]$Password) {
  # A Windows PowerShell native pipeline adds CRLF and may convert Unicode to ASCII.
  # Send exactly the UTF-8 bytes that Spring Security will see at login.
  $bytes=[Text.UTF8Encoding]::new($false,$true).GetBytes($Password)
  $process=[Diagnostics.Process]::new()
  try {
    if($bytes.Length -gt 72){throw 'Admin password exceeds 72 UTF-8 bytes.'}
    $info=$process.StartInfo
    $info.FileName=(Get-Command java.exe -CommandType Application | Select-Object -First 1).Source
    $info.Arguments='-cp "' + $ClassPath + '" Hash'
    $info.UseShellExecute=$false
    $info.CreateNoWindow=$true
    $info.RedirectStandardInput=$true
    $info.RedirectStandardOutput=$true
    $info.RedirectStandardError=$true
    if(!$process.Start()){throw 'Could not start the local BCrypt helper.'}
    $outputTask=$process.StandardOutput.ReadToEndAsync()
    $errorTask=$process.StandardError.ReadToEndAsync()
    $stream=$process.StandardInput.BaseStream
    try { $stream.Write($bytes,0,$bytes.Length) } finally { $stream.Close() }
    $process.WaitForExit()
    $encoded=$outputTask.GetAwaiter().GetResult()
    $null=$errorTask.GetAwaiter().GetResult()
    if($process.ExitCode -ne 0 -or $encoded -cnotmatch '\A\$2[aby]\$[0-9]{2}\$[./A-Za-z0-9]{53}\z'){throw 'BCrypt generation failed.'}
    return $encoded
  } finally {
    [Array]::Clear($bytes,0,$bytes.Length)
    $process.Dispose()
  }
}
function Plain([Security.SecureString]$s){$p=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($s);try{[Runtime.InteropServices.Marshal]::PtrToStringBSTR($p)}finally{[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($p)}}
function Sql([string]$text){$env:MYSQL_PWD=$rootText;try{$text|& mysql.exe --no-defaults --protocol=TCP --host=127.0.0.1 --port=3306 --user=root --database=rupeeflow --batch --skip-column-names --default-character-set=utf8mb4 2>$null;if($LASTEXITCODE){throw 'Local MySQL operation failed.'}}finally{Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue}}
try {
  $rootText=Plain(Read-Host 'LOCAL MySQL root password (hidden)' -AsSecureString)
  $rows=@(Sql "SELECT id,email FROM users WHERE role='ADMIN' AND status='ACTIVE' ORDER BY id;")
  if($rows.Count -ne 1){throw "Expected exactly one active ADMIN account; found $($rows.Count). Stop and inspect locally."}
  $fields=$rows[0] -split "`t"; if($fields.Count -ne 2 -or $fields[0] -notmatch '^[0-9]+$' -or [string]::IsNullOrWhiteSpace($fields[1])){throw 'Unexpected Admin identity response.'}
  $id=[int64]$fields[0]; $email=$fields[1]
  Write-Host "Active ADMIN account: id=$id email=$email"
  if((Read-Host 'Type RESET-LOCAL-ADMIN to confirm this account') -cne 'RESET-LOCAL-ADMIN'){throw 'Confirmation not given.'}
  $newText=Plain(Read-Host 'New Admin password (hidden)' -AsSecureString)
  if([string]::IsNullOrWhiteSpace($newText)){throw 'New password cannot be empty.'}
  $java=Join-Path $tmp 'Hash.java'; $cpFile=Join-Path $tmp 'classpath.txt'
  $javaSource='import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder; public class Hash { public static void main(String[] a) throws Exception { String p=new String(System.in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8); var encoder=new BCryptPasswordEncoder(); String hash=encoder.encode(p); if (!encoder.matches(p,hash)) System.exit(1); System.out.print(hash); } }'
  [IO.File]::WriteAllText($java, $javaSource, [Text.UTF8Encoding]::new($false))
  & (Join-Path $rootDir 'mvnw.cmd') -o -q -f (Join-Path $rootDir 'pom.xml') dependency:build-classpath "-Dmdep.outputFile=$cpFile" | Out-Null
  if($LASTEXITCODE -ne 0){throw 'Could not load cached backend dependencies.'}
  $cp=(Get-Content -LiteralPath $cpFile -Raw).Trim(); & javac.exe -cp $cp -d $tmp $java | Out-Null
  if($LASTEXITCODE -ne 0){throw 'Could not compile the local BCrypt helper.'}
  $hash=New-LocalAdminHash "$tmp;$cp" $newText
  $newText=$null
  $emailHex=[BitConverter]::ToString([Text.Encoding]::UTF8.GetBytes($email)).Replace('-','')
  $changed=Sql "START TRANSACTION;
    UPDATE users SET password_hash='$hash' WHERE id=$id AND role='ADMIN' AND status='ACTIVE' AND HEX(email)='$emailHex';
    SET @changed=ROW_COUNT();
    UPDATE refresh_tokens SET revoked_at=CURRENT_TIMESTAMP(6) WHERE @changed=1 AND user_id=$id AND revoked_at IS NULL;
    COMMIT;
    SELECT @changed;"
  if($changed -cne '1'){throw 'Confirmed Admin identity changed. No sessions were revoked.'}
  Write-Host 'PASS: confirmed local ACTIVE ADMIN password reset and refresh sessions revoked.'
} finally { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue; $rootText=$null;$newText=$null;$hash=$null; if(Test-Path -LiteralPath $tmp){Remove-Item -LiteralPath $tmp -Recurse -Force} }

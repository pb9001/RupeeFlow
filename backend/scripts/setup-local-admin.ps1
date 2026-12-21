[CmdletBinding()]
param(
  [string]$DatabaseUser = 'rupeeflow_user',
  [string]$DatabaseName = 'rupeeflow',
  [string]$dbHost = '127.0.0.1',
  [int]$Port = 3306,
  [switch]$ConfirmCreate
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

if ($dbHost -notin @('127.0.0.1', 'localhost', '::1') -or $DatabaseName -ne 'rupeeflow') {
  throw 'This utility permits only the local rupeeflow development database.'
}
$mysqlCommand = Get-Command mysql.exe -ErrorAction SilentlyContinue
if ($null -eq $mysqlCommand -or [string]::IsNullOrWhiteSpace($mysqlCommand.Source) -or !(Test-Path -LiteralPath $mysqlCommand.Source -PathType Leaf)) {
  throw 'mysql.exe was not found on PATH.'
}
$mysql = $mysqlCommand.Source

function Convert-SecureStringToPlainText([Security.SecureString]$Value) {
  $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
  try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}
function Invoke-Sql([string]$Sql, [string]$Password) {
  $env:MYSQL_PWD = $Password
  try {
    $arguments = @('--no-defaults', '--protocol=TCP', "--host=$dbHost", "--port=$Port", "--user=$DatabaseUser", "--database=$DatabaseName", '--batch', '--skip-column-names', '--default-character-set=utf8mb4')
    # Use PowerShell's native call operator so Windows PowerShell 5.1 starts
    # the resolved executable and accepts SQL through standard input.
    $rows = @($Sql | & $mysql @arguments 2>$null)
    if ($LASTEXITCODE) { throw 'Local MySQL operation failed.' }
    return $rows
  }
  finally { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
}
function New-LocalAdminHash([string]$HelperDirectory, [string]$ClassPath, [string]$PlainPassword) {
  $javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
  $helperClass = Join-Path $HelperDirectory 'Hash.class'
  if ($null -eq $javaCommand -or [string]::IsNullOrWhiteSpace($javaCommand.Source) -or !(Test-Path -LiteralPath $javaCommand.Source -PathType Leaf)) {
    throw 'java.exe was not found on PATH.'
  }
  if ([string]::IsNullOrWhiteSpace($ClassPath) -or !(Test-Path -LiteralPath $helperClass -PathType Leaf)) {
    throw 'The local BCrypt helper class was not found.'
  }
  $bytes = [Text.UTF8Encoding]::new($false, $true).GetBytes($PlainPassword)
  if ($bytes.Length -lt 8 -or $bytes.Length -gt 72) { throw 'Admin password must be between 8 and 72 UTF-8 bytes.' }
  $process = [Diagnostics.Process]::new()
  try {
    $process.StartInfo.FileName = $javaCommand.Source
    $process.StartInfo.Arguments = '-cp "' + $ClassPath + '" Hash'
    $process.StartInfo.WorkingDirectory = $HelperDirectory
    $process.StartInfo.UseShellExecute = $false
    $process.StartInfo.CreateNoWindow = $true
    $process.StartInfo.RedirectStandardInput = $true
    $process.StartInfo.RedirectStandardOutput = $true
    $process.StartInfo.RedirectStandardError = $true
    if (!$process.Start()) { throw 'Could not start the local BCrypt helper.' }
    $outputTask = $process.StandardOutput.ReadToEndAsync()
    $errorTask = $process.StandardError.ReadToEndAsync()
    try { $process.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length) }
    finally { $process.StandardInput.BaseStream.Close() }
    $process.WaitForExit()
    $encoded = $outputTask.GetAwaiter().GetResult()
    $null = $errorTask.GetAwaiter().GetResult()
    if ($process.ExitCode -ne 0 -or $encoded -cnotmatch '\A\$2[aby]\$[0-9]{2}\$[./A-Za-z0-9]{53}\z') { throw 'BCrypt generation failed.' }
    return $encoded
  }
  finally { [Array]::Clear($bytes, 0, $bytes.Length); $process.Dispose() }
}

$dbPassword = $null; $adminPassword = $null; $hash = $null; $tmp = $null
try {
  Write-Host 'PLAN ONLY unless -ConfirmCreate is supplied. Scope: insert one local ACTIVE ADMIN row; never update USER rows.'
  $dbPassword = Convert-SecureStringToPlainText (Read-Host "Local MySQL password for $DatabaseUser (hidden)" -AsSecureString)
  $email = Read-Host 'Admin email (private)'
  $displayName = Read-Host 'Admin display name (private; use Administrator)'
  if ([string]::IsNullOrWhiteSpace($email) -or [string]::IsNullOrWhiteSpace($displayName)) { throw 'Email and display name are required.' }
  $normalized = $email.Trim().ToLowerInvariant()
  $emailHex = [BitConverter]::ToString([Text.Encoding]::UTF8.GetBytes($email.Trim())).Replace('-', '')
  # Resolve by hex to avoid SQL quoting and reveal only masked metadata in output.
  $rows = @(Invoke-Sql "SELECT id,email,full_name,role,status FROM users WHERE HEX(email_normalized)='$emailHex';" $dbPassword)
  $adminRows = @($rows | Where-Object { ($_ -split "`t")[3] -eq 'ADMIN' })
  if ($adminRows.Count -gt 0) { throw 'An ADMIN account already exists for this normalized email; no duplicate was created.' }
  Write-Host "PLAN: create display name '$displayName', role ADMIN, status ACTIVE for the supplied email; existing USER data is untouched."
  if (!$ConfirmCreate) { Write-Host 'STOP: no account was changed. Re-run with -ConfirmCreate only after reviewing this scope.'; return }
  if ((Read-Host 'Type CREATE-LOCAL-ADMIN to approve the single-row local insert') -cne 'CREATE-LOCAL-ADMIN') { throw 'Creation confirmation was not given.' }
  $adminPassword = Convert-SecureStringToPlainText (Read-Host 'New Admin password (hidden)' -AsSecureString)
  $tmp = Join-Path ([IO.Path]::GetTempPath()) ('rupeeflow-admin-create-' + [guid]::NewGuid().ToString('N'))
  New-Item -ItemType Directory -Path $tmp | Out-Null
  $java = Join-Path $tmp 'Hash.java'; $cpFile = Join-Path $tmp 'classpath.txt'
  [IO.File]::WriteAllText($java, 'import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder; public class Hash { public static void main(String[] a) throws Exception { String p=new String(System.in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8); var e=new BCryptPasswordEncoder(); String h=e.encode(p); if(!e.matches(p,h)) System.exit(1); System.out.print(h); } }', [Text.UTF8Encoding]::new($false))
  & (Join-Path (Split-Path $PSScriptRoot -Parent) 'mvnw.cmd') -o -q -f (Join-Path (Split-Path $PSScriptRoot -Parent) 'pom.xml') dependency:build-classpath "-Dmdep.outputFile=$cpFile" | Out-Null
  if ($LASTEXITCODE) { throw 'Could not load cached backend dependencies.' }
  $cp = (Get-Content -LiteralPath $cpFile -Raw).Trim(); & javac.exe -cp $cp -d $tmp $java | Out-Null
  if ($LASTEXITCODE) { throw 'Could not compile the local BCrypt helper.' }
  $hash = New-LocalAdminHash $tmp "$tmp;$cp" $adminPassword
  $nameHex = [BitConverter]::ToString([Text.Encoding]::UTF8.GetBytes($displayName.Trim())).Replace('-', '')
  $sql = "START TRANSACTION; INSERT INTO users(full_name,email,email_normalized,password_hash,role,status) VALUES (CONVERT(UNHEX('$nameHex') USING utf8mb4),CONVERT(UNHEX('$emailHex') USING utf8mb4),CONVERT(UNHEX('$([BitConverter]::ToString([Text.Encoding]::UTF8.GetBytes($normalized)).Replace('-', ''))') USING utf8mb4),'$hash','ADMIN','ACTIVE'); COMMIT;"
  Invoke-Sql $sql $dbPassword | Out-Null
  Write-Host 'PASS: one local ACTIVE ADMIN account was created; the USER account was not updated.'
}
finally { $dbPassword = $null; $adminPassword = $null; $hash = $null; Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue; if ($tmp -and (Test-Path -LiteralPath $tmp)) { Remove-Item -LiteralPath $tmp -Recurse -Force } }

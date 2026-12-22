# One-time official Admin provisioning

This command is intended for a future owner-approved production operation after the backend build containing `AdminProvisioner` has been deployed or its exact production artifact has been obtained. It has **not** been run against production.

The runner is disabled during normal startup. It is registered only with Spring profile `provision-admin`, and `application-prod.properties` supplies the existing production datasource settings from `DB_HOST`, `DB_PORT` (optional), `DB_NAME` (defaults to `main`), `DB_USERNAME`, and `DB_PASSWORD`. Production config also requires `JWT_SECRET` and `TRUSTED_FRONTEND_ORIGIN` for application startup. Scheduler is disabled in the production profile by default. No SQL is sent from the shell; the provisioner uses JPA and the configured `PasswordEncoder`.

## Owner procedure (PowerShell)

1. Obtain the exact deployed backend JAR and the current production DB host, username, and password from the private production credential store. Do not use local DB values. Confirm the JAR contains this provisioner version.
2. Open a new interactive PowerShell terminal on the trusted operator machine. Set only process-scoped production variables. The example prompts keep database password and JWT signing key out of command arguments and do not persist them:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'prod,provision-admin'
$env:DB_HOST = Read-Host 'Production DB host from the private credential store'
$env:DB_PORT = Read-Host 'Production DB port (usually 3306)'
$env:DB_NAME = Read-Host 'Production DB name (confirm with owner; expected main)'
$env:DB_USERNAME = Read-Host 'Production DB username'
$dbSecret = Read-Host 'Production DB password (hidden)' -AsSecureString
$jwtSecret = Read-Host 'Production JWT_SECRET (hidden)' -AsSecureString
$origin = Read-Host 'Exact trusted production frontend HTTPS origin'
$toPlain = { param($s) $p=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($s); try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($p) } finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($p) } }
$env:DB_PASSWORD = & $toPlain $dbSecret
$env:JWT_SECRET = & $toPlain $jwtSecret
$env:TRUSTED_FRONTEND_ORIGIN = $origin
try {
  java -Dspring.main.web-application-type=none -Dspring.main.banner-mode=off -jar .\backend-0.0.1-SNAPSHOT.jar --create-official-admin
  if ($LASTEXITCODE -ne 0) { throw 'Provisioning failed; inspect sanitized application output before retrying.' }
} finally {
  Remove-Item Env:DB_PASSWORD,Env:JWT_SECRET,Env:DB_HOST,Env:DB_PORT,Env:DB_NAME,Env:DB_USERNAME,Env:TRUSTED_FRONTEND_ORIGIN,Env:SPRING_PROFILES_ACTIVE -ErrorAction SilentlyContinue
  $dbSecret = $null; $jwtSecret = $null
}
```

Use an interactive terminal so Java `System.console()` can prompt twice for the new ADMIN password without echoing it. Never pipe or redirect those prompts. The process clears the entered character arrays after use; as with Java `String` and BCrypt APIs, an immutable in-memory password copy exists briefly until garbage collection.

The runner first prints the JDBC-reported database host and database name and requires typing `CREATE-ADMIN:<host>/<database>` exactly. It refuses to proceed if the selected database differs from `DB_NAME`. The runner normalizes `rupeeflow.auth.india@gmail.com` with trim plus `Locale.ROOT` lowercase, refuses an existing ADMIN or USER with that normalized email, and inserts only one ACTIVE ADMIN row with a PasswordEncoder hash. It does not update users, profile, transactions, or other financial records. The unique `(email_normalized, role)` constraint is the final duplicate guard.

## Verification and shutdown

The success output names only `rupeeflow.auth.india@gmail.com (ACTIVE)`. Verify privately with a read-only account listing that exactly one normalized email row exists, its role is ADMIN and status ACTIVE, and ID 3 remains USER with its existing financial profile. Do not query or display password hashes. Then close the terminal; all supplied production environment variables are removed by `finally`. The runner can also be removed in a later source release after successful provisioning; no public or persistent admin registration endpoint is created.

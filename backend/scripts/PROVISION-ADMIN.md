# One-time official Admin provisioning

This command is intended for a future owner-approved production operation after the backend build containing `AdminProvisioner` has been deployed or its exact production artifact has been obtained. It has **not** been run against production.

The runner is disabled during normal startup. The normal `BackendApplication` dispatches to a separate minimal non-web provisioning context only when `SPRING_PROFILES_ACTIVE` explicitly contains `provision-admin`. That context loads JPA, the repositories/entities, a BCrypt `PasswordEncoder`, and the provisioner; it does not component-scan controllers, services, or `SecurityConfig`. `application-prod.properties` supplies the production datasource from `DB_HOST`, `DB_PORT` (optional), `DB_NAME` (defaults to `main`), `DB_USERNAME`, and `DB_PASSWORD`. The minimal context does not need `JWT_SECRET` or `TRUSTED_FRONTEND_ORIGIN`, because it does not load JWT or web security components. No SQL is sent from the shell; the provisioner uses JPA and the `PasswordEncoder` bean.

## Owner procedure (PowerShell)

1. Check out the intended backend commit and build its JAR locally, or obtain the exact JAR for that commit. Confirm the JAR contains `AdminProvisioningApplication`, `AdminProvisioner`, and `BackendApplication` with the explicit profile dispatch. Obtain production DB host, username, and password privately. Do not use local DB values.
2. Open a new interactive PowerShell terminal in the JAR directory (for this checkout, `E:\RupeeFlow\backend\target`). Set only process-scoped production datasource variables. `DB_USERNAME` must exactly match the Render `DB_USERNAME` setting; do not guess its format. This prompt does not echo the DB password:

```powershell
$env:SPRING_PROFILES_ACTIVE = 'prod,provision-admin'
$env:DB_HOST = Read-Host 'Production DB host from the private credential store'
$env:DB_PORT = Read-Host 'Production DB port (usually 3306)'
$env:DB_NAME = Read-Host 'Production DB name (confirm with owner; expected main)'
$env:DB_USERNAME = Read-Host 'Production DB username'
$dbSecret = Read-Host 'Production DB password (hidden)' -AsSecureString
$toPlain = {
  param($s)
  $p = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
  try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($p) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($p) }
}
$env:DB_PASSWORD = & $toPlain $dbSecret
try {
  $javaArgs = @(
    '-Dspring.main.web-application-type=none'
    '-Dspring.main.banner-mode=off'
    '-jar'
    '.\backend-0.0.1-SNAPSHOT.jar'
    '--create-official-admin'
  )
  & java @javaArgs
  if ($LASTEXITCODE -ne 0) { throw 'Provisioning failed; inspect sanitized application output before retrying.' }
} finally {
  Remove-Item Env:DB_PASSWORD,Env:DB_HOST,Env:DB_PORT,Env:DB_NAME,Env:DB_USERNAME,Env:SPRING_PROFILES_ACTIVE -ErrorAction SilentlyContinue
  $dbSecret = $null
}
```

`BackendApplication` routes this invocation to `AdminProvisioningApplication` based on the explicit `provision-admin` profile. The JVM arguments are passed as a PowerShell array so each `-D` option reaches Java intact. The provisioning context is non-web and does not load `SecurityConfig`; normal starts without the explicit profile continue through the unchanged web application path.

Use an interactive terminal so Java `System.console()` can prompt twice for the new ADMIN password without echoing it. Never pipe or redirect those prompts. The process clears the entered character arrays after use; as with Java `String` and BCrypt APIs, an immutable in-memory password copy exists briefly until garbage collection.

The runner first prints the JDBC-reported database host and database name and requires typing `CREATE-ADMIN:<host>/<database>` exactly. It refuses to proceed if the selected database differs from `DB_NAME`. The runner normalizes `rupeeflow.auth.india@gmail.com` with trim plus `Locale.ROOT` lowercase, refuses an existing ADMIN or USER with that normalized email, and inserts only one ACTIVE ADMIN row with a PasswordEncoder hash. It does not update users, profile, transactions, or other financial records. The unique `(email_normalized, role)` constraint is the final duplicate guard.

## Verification and shutdown

The success output names only `rupeeflow.auth.india@gmail.com (ACTIVE)`. Verify privately with a read-only account listing that exactly one normalized email row exists, its role is ADMIN and status ACTIVE, and ID 3 remains USER with its existing financial profile. Do not query or display password hashes. Then close the terminal; all supplied production environment variables are removed by `finally`. The runner can also be removed in a later source release after successful provisioning; no public or persistent admin registration endpoint is created.

# Phase 10.3 — Cloud MySQL Deployment

Status: **closed — all cloud deployment verification completed successfully**.

No cloud connection, schema import, database modification, deployment, commit, or
push has been performed by this agent. No password is requested or stored here.

## Local schema verification

`rupeeflow_cloud_schema.sql` was inspected against the current Java entities and
the original schemas:

| Check | Result |
|---|---|
| Tables | PASS — 18 |
| Foreign-key clauses | PASS — 24 |
| Default anonymous categories | PASS — 16 |
| Money columns | PASS — `DECIMAL(15,2)` consistent with entities |
| Transaction indexes | PASS — `idx_tx_user_date`, `idx_tx_user_category_date` |
| Unique constraints/indexes | PASS — token hashes, user email/profile, split/payment relationships, category and notification constraints |
| Entity table/FK mappings | PASS — all current entity tables and relationship columns represented |
| Prohibited statements/data | PASS — no `CREATE DATABASE`, `DROP DATABASE`, `CREATE USER`, user rows, or local financial rows |
| MySQL 8.4 compatibility review | PASS — InnoDB, utf8mb4, `DATETIME(6)`, `CHECK`, `CURRENT_TIMESTAMP(6)`, `ON UPDATE`, indexes, and FK syntax are supported constructs |

The schema intentionally begins with `USE main`; it does not create or drop the
database. The import must only be attempted after the owner verifies that `main`
is empty and grants the required DDL/DML permissions to the supplied account.

## Owner-side prerequisites

Install or use a trusted MySQL 8.4-compatible client (`mysql.exe`) or MySQL Shell
(`mysqlsh`). Do not install a paid product. Ensure the Enzonic CA certificate is
trusted by the client/operating system. If Enzonic provides a CA PEM, save it
outside Git with a restrictive ACL and use `--ssl-ca=<absolute-path>`; do not use
`--skip-ssl`, `--ssl-mode=DISABLED`, `--ssl-verify-server-cert=0`, or a guessed CA.

The following commands never put the password in the command line or chat. The
final `--password` option causes the client to prompt interactively.

```powershell
$mysql = 'mysql.exe' # or an absolute path to the trusted mysql client
$hostName = 'rupeeflow-ktbhyv.db.enzonic.com'
$dbName = 'main'
$dbUser = 'u_cq79sjhbzo.rupeeflow-ktbhyv'
$tls = @('--ssl-mode=VERIFY_IDENTITY', '--ssl-ca=C:\Program Files\Git\mingw64\etc\ssl\certs\ca-bundle.crt')

& $mysql --protocol=TCP --host=$hostName --port=3306 --user=$dbUser @tls --database=$dbName --password
```

The command must fail if the certificate is untrusted or its hostname does not
match `rupeeflow-ktbhyv.db.enzonic.com`. Do not bypass that failure. If the client
does not support `VERIFY_IDENTITY`, stop and use MySQL Shell or a compatible
client rather than weakening verification.

## Read-only preflight

Run this only after the secure connection succeeds. It performs no writes:

```powershell
$preflight = @'
SELECT DATABASE() AS database_name, CURRENT_USER() AS authenticated_user,
       @@hostname AS server_host, @@port AS server_port,
       @@version AS mysql_version, @@version_comment AS version_comment,
       @@require_secure_transport AS require_secure_transport;
SHOW STATUS LIKE 'Ssl_cipher';
SHOW STATUS LIKE 'Ssl_version';
SHOW GRANTS;
SELECT table_name
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'
ORDER BY table_name;
SELECT COUNT(*) AS existing_table_count
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE';
'@
$preflight | & $mysql --protocol=TCP --host=$hostName --port=3306 --user=$dbUser @tls --database=$dbName --password
```

Expected before import: `database_name=main`, the Enzonic host and MySQL 8.4.x,
secure transport enabled or TLS visibly negotiated by the client, and
`existing_table_count=0`. The owner must inspect `SHOW GRANTS` and confirm the
account has only the required deployment permissions. Do not proceed if any
table or local data exists; stop and investigate instead.

## Import gate and exact procedure

Only after the owner confirms the preflight output shows an empty `main` database
and a verified TLS identity:

```powershell
$schema = (Resolve-Path '.\rupeeflow_cloud_schema.sql').Path
Get-Content -Raw -LiteralPath $schema |
  & $mysql --protocol=TCP --host=$hostName --port=3306 --user=$dbUser @tls --database=$dbName --password
if ($LASTEXITCODE -ne 0) { throw "Cloud schema import failed with exit code $LASTEXITCODE" }
```

This imports only the repository schema. It does not import `rupeeflow_schema.sql`,
`rupeeflow_test_schema.sql`, application records, credentials, or local users.
Because DDL can auto-commit, stop on the first error and do not blindly rerun.

## Read-only post-import verification

Run after a successful import:

```powershell
$postflight = @'
SELECT COUNT(*) AS table_count
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE';
SELECT COUNT(*) AS foreign_key_count
FROM information_schema.referential_constraints
WHERE constraint_schema = DATABASE();
SELECT constraint_type, COUNT(*) AS constraint_count
FROM information_schema.table_constraints
WHERE constraint_schema = DATABASE()
GROUP BY constraint_type
ORDER BY constraint_type;
SELECT COUNT(*) AS check_constraint_count
FROM information_schema.check_constraints
WHERE constraint_schema = DATABASE();
SELECT COUNT(*) AS index_count
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND index_name <> 'PRIMARY';
SELECT COUNT(*) AS default_category_count
FROM main.categories WHERE user_id IS NULL;
SELECT COUNT(*) AS user_count FROM main.users;
SELECT COUNT(*) AS financial_profile_count FROM main.financial_profiles;
SELECT COUNT(*) AS transaction_count FROM main.transactions;
SELECT COUNT(*) AS income_source_count FROM main.income_sources;
SELECT COUNT(*) AS budget_count FROM main.budgets;
SELECT COUNT(*) AS savings_goal_count FROM main.savings_goals;
SELECT COUNT(*) AS contribution_count FROM main.savings_contributions;
SELECT COUNT(*) AS notification_count FROM main.notifications;
SELECT table_name, index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS columns
FROM information_schema.statistics
WHERE table_schema = DATABASE()
GROUP BY table_name, index_name, non_unique
ORDER BY table_name, index_name;
SELECT table_name, constraint_name, column_name, referenced_table_name, referenced_column_name
FROM information_schema.key_column_usage
WHERE table_schema = DATABASE() AND referenced_table_name IS NOT NULL
ORDER BY table_name, constraint_name, ordinal_position;
'@
$postflight | & $mysql --protocol=TCP --host=$hostName --port=3306 --user=$dbUser @tls --database=$dbName --password
```

Expected: 18 tables, 24 foreign-key constraints, 16 default categories, zero
users and zero rows in all financial/application tables listed above. Index and
FK detail output must include the schema-defined names and columns. Record the
actual output and timestamps here before closing this phase.

## Actual cloud results

Owner-side execution succeeded for the connectivity, preflight, import, and initial
schema checks:

| Result | Verified value |
|---|---|
| Provider/database | Enzonic MySQL 8.4.13 / `main` |
| Certificate | Public Let's Encrypt certificate, ISRG Root X2 |
| MySQL CLI verification | Authenticated with `VERIFY_IDENTITY` |
| Trusted CA bundle | `C:\Program Files\Git\mingw64\etc\ssl\certs\ca-bundle.crt` |
| Routed CLI username | `u_cq79sjhbzo.rupeeflow-ktbhyv` |
| `CURRENT_USER()` | `u_cq79sjhbzo@%` |
| TLS | TLSv1.3, `TLS_AES_128_GCM_SHA256` |
| Pre-import state | Empty database confirmed |
| Import | `rupeeflow_cloud_schema.sql` imported successfully |
| Post-import structure | 18 tables, 24 foreign keys, 16 default categories |
| Seed integrity | Zero duplicate seed records and zero seed warnings |
| Private data | All 18 private-data count checks returned zero |

The owner then completed the remaining read-only SQL inventory checks:

| Inventory | Owner result | Expected schema alignment |
|---|---:|---|
| Tables | 18 | PASS |
| Foreign keys | 24 | PASS |
| Indexes | 49 | PASS; includes all five named performance indexes |
| Constraints | 88 | PASS; deployed unique, primary, check, and foreign-key definitions match the schema |
| Decimal columns | 15 | PASS; every column is `DECIMAL(15,2)` |
| Default categories | 16 | PASS |
| Private-data rows | 0 across all 18 checks | PASS |
| TLS CLI session | TLS 1.3 with `VERIFY_IDENTITY` | PASS |

The five required named performance indexes are `idx_tx_user_date`,
`idx_tx_user_category_date`, `idx_budget_period`, `idx_bill_due`, and
`idx_notification_user_read`. The exact deployed definitions should remain in the
owner's SQL output for audit; no write query is required.

## Remaining owner-side read-only checks

Run with the already verified CLI variables and interactive password prompt. These
queries do not modify data:

```powershell
$structure = @'
SELECT table_name, index_name, non_unique,
       GROUP_CONCAT(column_name ORDER BY seq_in_index) AS indexed_columns
FROM information_schema.statistics
WHERE table_schema = DATABASE()
GROUP BY table_name, index_name, non_unique
ORDER BY table_name, index_name;
SELECT table_name, constraint_name, constraint_type
FROM information_schema.table_constraints
WHERE table_schema = DATABASE()
  AND constraint_type IN ('UNIQUE','PRIMARY KEY','CHECK')
ORDER BY table_name, constraint_type, constraint_name;
SELECT table_name, column_name, column_type, numeric_precision, numeric_scale,
       is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND data_type IN ('decimal','numeric')
ORDER BY table_name, ordinal_position;
SELECT table_name, constraint_name, check_clause
FROM information_schema.check_constraints
WHERE constraint_schema = DATABASE()
ORDER BY table_name, constraint_name;
'@
$structure | & $mysql --protocol=TCP --host=$hostName --port=3306 --user=$dbUser @tls --database=$dbName --password
if ($LASTEXITCODE -ne 0) { throw "Read-only structure verification failed" }
```

Confirm the output includes `idx_tx_user_date`,
`idx_tx_user_category_date`, all token/email/profile/category/payment/split
uniqueness rules, and scale `2` for every financial `DECIMAL(15,2)` column.

## Java 21 JDBC truststore and routing probe

The JDBC username must be the exact routed username accepted by the CLI:
`u_cq79sjhbzo.rupeeflow-ktbhyv`, not merely `u_cq79sjhbzo`. The following
owner-side PowerShell block finds the existing MySQL Connector/J jar, compiles a
temporary Java 21 probe, reads the password from the console, opens one verified
TLS connection, runs only `SELECT 1`, then removes its temporary files. It does
not start Spring Boot or insert records.

```powershell
$javaHome = Join-Path $env:USERPROFILE '.jdks\temurin-21.0.13.1'
$env:JAVA_HOME = $javaHome
$env:Path = "$javaHome\bin;$env:Path"
$mysqlJar = Get-ChildItem "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j" -Recurse -Filter 'mysql-connector-j-*.jar' |
  Sort-Object LastWriteTime -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $mysqlJar) { throw 'Existing MySQL Connector/J dependency was not found' }
$probeDir = Join-Path ([IO.Path]::GetTempPath()) ('rupeeflow-jdbc-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $probeDir | Out-Null
$source = Join-Path $probeDir 'VerifyJdbc.java'
@'
import java.io.Console;
import java.sql.*;
public class VerifyJdbc {
  public static void main(String[] args) throws Exception {
    String host = "rupeeflow-ktbhyv.db.enzonic.com";
    String user = "u_cq79sjhbzo.rupeeflow-ktbhyv";
    String url = "jdbc:mysql://" + host + ":3306/main?sslMode=VERIFY_IDENTITY&serverTimezone=UTC";
    Console console = System.console();
    if (console == null) throw new IllegalStateException("Interactive console required");
    char[] password = console.readPassword("Enzonic password (not echoed): ");
    try (Connection c = DriverManager.getConnection(url, user, new String(password));
         Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT 1")) {
      if (!r.next() || r.getInt(1) != 1) throw new IllegalStateException("SELECT 1 failed");
      System.out.println("JDBC TLS identity and routed username verified: " + c.getMetaData().getDatabaseProductVersion());
    } finally { java.util.Arrays.fill(password, '\0'); }
  }
}
'@ | Set-Content -LiteralPath $source -Encoding ASCII
try {
  & "$javaHome\bin\javac.exe" -cp $mysqlJar -d $probeDir $source
  if ($LASTEXITCODE -ne 0) { throw 'JDBC probe compilation failed' }
  & "$javaHome\bin\java.exe" -cp "$probeDir;$mysqlJar" VerifyJdbc
  if ($LASTEXITCODE -ne 0) { throw 'JDBC probe failed' }
} finally { Remove-Item -LiteralPath $probeDir -Recurse -Force }
```

Copy-paste execution command: run the complete block above from a PowerShell
window launched with the requested Java installation available. It prompts for
the password through `System.console().readPassword`, verifies the hostname via
`sslMode=VERIFY_IDENTITY`, runs only `SELECT 1`, and removes the generated probe
directory in `finally`. Do not replace the routed username with the shorter CLI
account name and do not add the password to any command, environment file, or
report.

Java 21 normally uses its bundled `cacerts` truststore. Verify the expected root
is present before running the probe; do not replace the truststore or disable
hostname verification:

```powershell
& "$javaHome\bin\keytool.exe" -list -cacerts -storepass changeit |
  Select-String -Pattern 'ISRG Root X2|Let.s Encrypt'
```

If the root is absent, obtain the provider-approved CA chain and pass it as a
temporary explicit truststore to the probe; do not import unverified certificates
or weaken `VERIFY_IDENTITY`. Record the actual Java probe and truststore output
above after execution.

Production configuration remains environment-driven: set the Render backend's
`DB_USERNAME` secret value to `u_cq79sjhbzo.rupeeflow-ktbhyv`; no source-file
change is needed or desirable. `application-prod.properties` already reads
`DB_USERNAME` without a default.

## Final JDBC verification result

The owner executed the corrected Java 21 probe successfully using ASCII source
encoding and explicit database identity/TLS checks:

| Check | Result |
|---|---|
| Database | `main` |
| Authenticated user | `u_cq79sjhbzo@%` |
| MySQL version | 8.4.13 |
| SSL mode | `VERIFY_IDENTITY` |
| TLS version | TLSv1.3 |
| TLS cipher | `TLS_AES_128_GCM_SHA256` |
| JDBC verification | PASS |
| Temporary files | Removed successfully |

All previous cloud SQL verification checks also passed: 18 tables, 24 foreign
keys, 49 indexes, 88 constraints, 15 `DECIMAL(15,2)` columns, 16 default
categories, five named performance indexes, and zero private-data rows.

## Closure

Phase 10.3 is officially **completed and closed**. Database identity, routed JDBC
authentication, TLS hostname verification, and Java certificate trust are
verified. The production username is configured through
`DB_USERNAME=u_cq79sjhbzo.rupeeflow-ktbhyv`; no source-file credential was added.

RupeeFlow is ready for Phase 10.4. No application startup, additional database
writes, deployment, commit, push, or paid service was used. Budget remains ₹0.

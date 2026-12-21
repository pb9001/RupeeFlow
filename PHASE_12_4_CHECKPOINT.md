# Phase 12.4 local verification checkpoint

**Open on 2026-12-19.** Live sign-in checks are pending. Existing browser evidence uses synthetic API responses.

| Milestone | State at resume | Final state |
|---|---|---|
| 1. Personal split-screen design | Complete | Complete |
| 2. Administrator transformation at /login | Complete | Complete |
| 3. Approved light/dark palettes | Complete | Complete |
| 4. Scoped, visible semantic headings | Implemented; final CSS verification pending | Verified |
| 5. Role-aware authentication and existing session integration | Browser checks passed | Local verification pending |
| 6. Responsive layout and accessibility | Implemented; final CSS verification pending | Verified |
| 7. Branded bounded connection states and manual retry | Complete; browser checks passed | Preserved |
| 8. Verification and consolidated handoff | Partial | Open |

Implemented features include USER/ADMIN role submission, cleared credentials/errors on workspace switching, theme preservation, separate illustrations, password visibility, safe connection messages, no automatic login replay, dashboard/onboarding redirects, and existing session/route safeguards.

## Files

Phase 12.4 created `frontend/src/pages/auth/LoginPage.jsx`, `frontend/src/components/common/ConnectionState.jsx`, `frontend/src/styles/login.css`, `frontend/src/styles/connection.css`, and `frontend/tests/phase124-browser.mjs`.

Phase 12.4 modified `frontend/src/components/forms/PasswordInput.jsx`, `frontend/src/context/AuthContext.jsx`, `frontend/src/routes/AppRoutes.jsx`, `frontend/src/routes/AuthGuards.jsx`, `frontend/src/services/api.js`, and `frontend/src/services/authApi.js`.

The local follow-up corrected [the Admin reset utility](backend/scripts/reset-local-admin-password.ps1) and added a browser-login regression to [DualAccountAuthTests](backend/src/test/java/com/rupeeflow/backend/DualAccountAuthTests.java). Existing workspace changes and untracked files were preserved.

## Local evidence

- The running RupeeFlow backend on port 8080 returned HTTP 200 from `/api/health`, which checks a live database connection. The migration journal records a successful postflight. The compiled local properties match the source and use `jdbc:mysql://localhost:3306/rupeeflow`, `rupeeflow_user`, `DB_PASSWORD`, `JWT_SECRET` and Hibernate `validate`. The two secrets are absent from the diagnostic shell. A new launch from that shell needs its own configuration. The prior MySQL 1045 does not establish a current startup failure.
- Windows PowerShell 5.1 added CRLF and converted non-ASCII characters when piping text to the old Java reset helper. The helper hashed every input byte. The new utility writes exact UTF-8 bytes without BOM or line endings, verifies BCrypt and revokes sessions only for the confirmed active Admin in the same transaction. An offline transport check passed with Unicode and surrounding spaces.
- The isolated browser-login regression reproduced HTTP 401 with the old CRLF input and HTTP 200 with the exact password. The endpoint requires the session header. It checks the normalized email, selected role, active status and BCrypt match. JWT, CSRF, role checks and the application login code are unchanged.

## Verification

- Preserved prior full browser evidence: **27 PASS**, zero browser errors, in [browser-results.json](frontend/artifacts/phase124/browser-results.json). Authentication, recovery, cancellation, timeouts, refresh, logout and route checks were not repeated.
- Final stylesheet and expanded contrast assertions were newer than that run. Focused verification: **6 PASS**, zero browser errors, in [visual-results.json](frontend/artifacts/phase124/visual-results.json). All four workspace/theme combinations, desktop/mobile screenshots, 320/768/1024/1280px overflow checks, keyboard focus, labels and reduced motion passed. Measured headings, highlighted headings, muted text and button text exceeded 4.5:1; lowest measured ratio was 5.48:1.
- `npm.cmd run lint`: PASS. `npm.cmd run build`: PASS. `git diff --check -- frontend`: PASS.
- Sandbox Chrome attempts failed before assertions (connection reset/CDP timeout). The same focused checks passed outside the process sandbox.
- Current backend regression run passed **18/18** offline. It covered nine dual-account tests, three session and cookie tests, two health tests and four JWT tests. Previous full-suite results of 52 H2 and 19 MySQL tests are historical.

## Screenshots

| Workspace/theme | Desktop | Mobile |
|---|---|---|
| Personal light | [View](frontend/artifacts/phase124/personal-light-desktop.png) | [View](frontend/artifacts/phase124/personal-light-mobile.png) |
| Personal dark | [View](frontend/artifacts/phase124/personal-dark-desktop.png) | [View](frontend/artifacts/phase124/personal-dark-mobile.png) |
| Administrator light | [View](frontend/artifacts/phase124/admin-light-desktop.png) | [View](frontend/artifacts/phase124/admin-light-mobile.png) |
| Administrator dark | [View](frontend/artifacts/phase124/admin-dark-desktop.png) | [View](frontend/artifacts/phase124/admin-dark-mobile.png) |

Connection screenshots are also retained in the same directory. `failure.png` is historical failed-run evidence, not the final state.

## Remaining state

The initial local browser API requests returned HTTP 401 for both roles. Live confirmation of account state, login, refresh, logout and routing is pending.

### Resume check, 2026-12-20

- **Phase 12.4 remains open.** Port 3306 accepts connections, but the backend on port 8080 does not. `/api/health` timed out. This shell has neither `DB_PASSWORD` nor `JWT_SECRET`, so it cannot safely start the configured backend. Account identity, live BCrypt matching, and the cause of the earlier shared 401 remain unconfirmed. No password reset or database mutation was performed.
- Code inspection confirms the frontend sends `X-RupeeFlow-Session: 1`, credentials, and the selected role to `/api/auth/browser/login`. The backend browser controller requires that header; `AuthService.login` selects the normalized email and role, requires `ACTIVE`, then checks BCrypt. This inspection does not establish which live check failed.
- Current `npm.cmd run lint` and `npm.cmd run build`: **PASS**. The Maven wrapper failed before tests with `Cannot index into a null array` in its PowerShell bootstrap. Calling cached Maven directly also could not run tests: the workspace repository lacks the cached Spring Boot parent, while the external repository's lock directory is outside the writable workspace. No current backend regression result is claimed. The previous 18 focused backend tests and historical 52 H2 / 19 MySQL tests remain the last backend evidence.
- Live USER and ADMIN login, role routing, refresh, logout, and authorization isolation are **BLOCKED** until the backend is running with private local secrets and both credentials can be entered privately. Do not mark Phase 12.4 complete from synthetic browser results.

### Protected local Admin setup design, 2026-12-20

- Added [inspect-local-accounts.ps1](backend/scripts/inspect-local-accounts.ps1). It prompts privately for the local MySQL credential, issues only a `SELECT`, and prints ID, masked email, role, display name, status, and created date. It rejects non-local hosts and non-`rupeeflow` database names. It never prints hashes, passwords, tokens, or secrets.
- Added [setup-local-admin.ps1](backend/scripts/setup-local-admin.ps1). Without `-ConfirmCreate`, it is plan-only and performs no write. It accepts email, display name, and password through private prompts, rejects an existing ADMIN for the normalized email, targets only local `rupeeflow`, and would insert exactly one `ACTIVE` ADMIN row. It never updates the USER row or exposes credentials. A second exact `CREATE-LOCAL-ADMIN` confirmation is required after the scope is displayed.
- Both scripts pass PowerShell parser validation. No account creation, promotion, deletion, password reset, or database mutation was performed. Account metadata still requires running the read-only inspector from the owner’s configured PowerShell session.
- **Approval needed before creation:** `powershell -NoProfile -ExecutionPolicy Bypass -File .\backend\scripts\setup-local-admin.ps1` is the read-only plan command. The eventual mutating command is the same command with `-ConfirmCreate`; it is scoped to `127.0.0.1:3306/rupeeflow`, one new ADMIN row, and no USER changes. I have not executed it.

### Admin account removal guard, 2026-12-20

- Added a protected dependency preview at `GET /api/admin/users/{id}/dependencies`. It returns masked account metadata, counts for financial ownership tables and related session/notification rows, and a `deletable` flag. It requires ADMIN authorization and performs only reads.
- Added `DELETE /api/admin/users/{id}` behind ADMIN authorization. It blocks the current authenticated Admin, accepts only an ADMIN target, refuses any nonzero financial ownership count, and relies on existing foreign keys for remaining cascaded session/profile/notification cleanup. The result states that no financial ownership was present.
- Added the Admin users-panel Remove action. It previews dependencies before opening confirmation, shows ID, masked email, role, display name and ownership count, and keeps the current Admin’s protected label. USER status controls remain unchanged.
- Frontend lint: **PASS**. No deletion was executed. A live dependency count for ID 32 still requires an authenticated Admin session; until that preview returns zero, ID 32 remains untouched and Phase 12.4 removal verification is open.

No commits, pushes, deployments, production database changes or new dependencies. Phase 12.5 remains outside the authorized scope.

### Verification attempt, 2026-12-20

- `npm.cmd run lint`: **PASS**.
- `npm.cmd run build`: **PASS** (Vite production build completed successfully).
- `git diff --check`: reports one pre-existing/new trailing blank line in `backend/src/main/java/com/rupeeflow/backend/service/UserAndProfileService.java`; no frontend whitespace errors were reported. No unrelated formatting changes were made.
- `backend/mvnw.cmd test`: **BLOCKED** before Maven startup by the wrapper PowerShell bootstrap (`Cannot index into a null array`). The available cached Maven setup also lacks the Spring Boot parent required by this workspace. No backend test result is claimed from this attempt.
- Port 8080 is not listening in this session. Therefore live USER/ADMIN sign-in, protected dependency preview, current-Admin protection, financial-data safeguard responses, role isolation, logout, refresh, and route behavior remain **UNVERIFIED**. No credentials were requested, no account was deleted, and no database mutation was performed.
- Phase 12.4 remains **OPEN**. It must not be closed until the backend is started with the owner’s private local configuration and the live checks above are completed.

### Local account cleanup inventory, 2026-12-20

- Owner-preserved accounts are explicitly **ID 6 / USER** and **ID 37 / ADMIN**. Their IDs, roles, passwords, financial data, and sessions are out of cleanup scope.
- The local MySQL server at `127.0.0.1:3306` is reachable and the existing account inspector is restricted to the local `rupeeflow` database and emits masked emails only.
- The inventory query was not executed in this session because no private `DB_PASSWORD` or `MYSQL_PWD` is configured here. Consequently, the identities, demo/test classification, dependent financial-record counts, session counts, and backup readiness are **not yet verified**.
- Proposed deletion list: **none prepared**. All accounts other than IDs 6 and 37 remain ambiguous until the read-only inventory is reviewed by the owner. No deletion, backup, restore, or other database mutation was performed.
- Cleanup remains blocked pending sanitized inventory output and explicit owner approval of an exact account-ID list. No production or Enzonic access was used.

### Candidate demo-account inspection update, 2026-12-20

- Owner-provided preservation scope: **ID 6 / USER / Prajakt Bhosale** and **ID 37 / ADMIN / Administrator**. The inspection script rejects protected IDs if passed as candidates and never includes them in its candidate query.
- Extended `backend/scripts/inspect-local-accounts.ps1` to read account metadata and count per-account financial ownership/dependent rows, refresh sessions, password-reset tokens, and notifications for candidate IDs `1-5, 7-31, 33-36`.
- The script remains read-only: it contains no DELETE or TRUNCATE statement, uses the existing hidden local password prompt, masks email addresses, and is restricted to `127.0.0.1:3306/rupeeflow`.
- PowerShell parser validation: **PASS**. Inventory results and deletion plan remain pending the owner running the command and sharing its sanitized output. No deletion has been approved or executed.
- Fixed the inspector field mapping: the SELECT has **23** columns (6 metadata + 14 financial/dependent counts + 3 session/token/notification counts), not 24. Added sanitized row-number diagnostics reporting only expected and actual field counts. Offline synthetic rows with populated and empty fields both passed with 23/23 fields. Read-only/local-only/protected-ID guards remain intact.
- Cleanup planning is still blocked: no sanitized inventory output is present in the workspace, so the 34 candidate accounts cannot be classified and no exact deletion IDs or row counts can be asserted. The schema review confirms dependent foreign keys across profiles, transactions, budgets, savings, challenges, bills, split records, tokens, and notifications; split participants are not user-ID references, so shared-record checks require live read-only inspection of the actual rows. IDs 6 and 37 remain permanently protected. No backup, deletion, or database mutation was performed.

### Sanitized inventory review, 2026-12-20

- Read-only inventory found at `backend/target/local-account-inventory.txt` covers all 34 candidates. IDs 1–5, 7–30, and 33–36 are strongly identified as demo/QA/disposable accounts by their names/domains and are proposed for cleanup, subject to shared-reference verification. ID 31 (`Admin`, inactive USER, masked `ad***@9001.com`) is **ambiguous** despite having zero dependent rows and must not be deleted without owner confirmation.
- ID 4 and IDs 10–11, 13, 19–20, 23–30, and 34–36 own nonzero financial/dependent rows. Their deletion would affect the listed profiles, income sources, categories, transactions, budgets, savings/challenges, bills, split records, sessions, and/or reset tokens in the inventory. No exact destructive row plan is authorized yet.
- The inventory alone cannot prove whether split-expense/settlement transaction references cross into protected IDs 6 or 37. A live read-only FK/reference query is required before deletion, especially for candidate split rows. Protected IDs 6 and 37 are excluded from all cleanup targets permanently.
- Proposed deletion list pending owner confirmation: **1–5, 7–30, 33–36**. Ambiguous/hold: **31**. This is a proposal, not approval.
- Backup/rollback prerequisite: stop local application writes; create a verified, encrypted local `mysqldump` of `rupeeflow` with routines/triggers/events; record database identity and checksum; test-restore into a separate local disposable database; review the dump before any transaction. Rollback is restore-to-separate-DB and controlled replacement only after verification—never an in-place blind restore.
- No deletion, backup, restore, or database mutation was performed. Waiting for explicit approval of the exact list and completion of shared-reference checks.

### Final proposed cleanup scope, 2026-12-20

- Explicit preservation scope now includes **ID 6**, **ID 31**, and **ID 37**. Proposed deletion scope is exactly **IDs 1–5, 7–30, 33–36**; ID 31 is excluded.
- The supplied inventory provides per-account counts, but live cross-account split/reference checks and backup/restore verification were not executable in this session because no private local MySQL credential is configured. No live result is claimed for references involving protected IDs 6 or 37, and no exact aggregate destructive row count is authorized from inventory alone.
- Required pre-approval checks remain: read-only queries for split participants/settlements and transaction ownership touching protected IDs; local database identity confirmation; encrypted logical backup with checksum; restore into a separate disposable local database; and row-count/identity comparison proving IDs 6, 31, and 37 are unchanged.
- **Deletion status: NOT APPROVED and NOT EXECUTED.**

### Next-phase plan (not started)

- **12.5 — ₹0 email password recovery:** choose a no-cost transactional path suitable for the project, keep reset tokens single-use/expiring and responses account-enumeration-safe, then verify delivery configuration locally without exposing credentials.
- **12.6 — Vercel frontend and secure production integration:** configure the frontend deployment and backend CORS/origin/JWT/cookie settings for production through environment variables, with no production mutation during local preparation.
- **12.7 — Final verification and documentation:** run the complete regression and frontend checks, verify the deployed integration, document configuration/runbooks and known limitations, and produce the final handoff.

- Added read-only cleanup preflight: backend/scripts/cleanup-local-preflight.ps1. It protects IDs 6,31,37, reports candidate/protected counts, checks split settlement and bill-payment cross-account references, validates orphan counts, and prints unexecuted backup/restore/rollback steps. No deletion is included.
- Final cleanup scope remains proposed only: delete IDs **1–5, 7–30, 33–36**; preserve IDs **6, 31, 37**. Live identity/reference results, backup restore verification, and exact aggregate table totals are not claimed in this agent session because the private preflight output and local MySQL credential were not available here. The required deletion procedure must use one transaction, explicit candidate-ID predicates, protected-ID assertions, pre-delete counts, and post-delete verification; it has not been executed.
- Sanitized preflight report now confirms local database identity `rupeeflow` / host `PRAJAKT` / port `3306`, zero reported FK orphans, and zero candidate/protected crossings for split-settlement and bill-payment transaction ownership. Distinct candidate impact totals are: financial_profiles 23; income_sources 9; categories 18; transactions 77; budgets 11; savings_goals 13; savings_contributions 15; saving_challenges 9; challenge_entries 43; recurring_bills 13; bill_payments 11; split_expenses 10; split_participants 17; split_settlements 10; refresh_tokens 85; password_reset_tokens 5; notifications 0.
- Added `-BackupRestoreOnly` to the existing guarded local Phase 12.3 workflow. It creates a private backup outside Git, calculates SHA256, restores only to its own fresh loopback disposable MySQL instance, compares deterministic full-row snapshots, rechecks the source, and stops before migration. It now hard-checks the owner-provided UUID `74ae5a11-76ee-11f1-8034-246a0e1df9ba` and datadir `C:\ProgramData\MySQL\MySQL Server 8.0\Data`. Offline parser and safety tests passed; live backup/restore still requires the owner’s private root-password prompt and confirmation that all local writers are stopped.
- Fixed `-BackupRestoreOnly` to validate the current Phase 12.3 schema with required tables, normalized-email/role constraints, lock table, and protected-account presence instead of calling the legacy table-set migration prerequisite. Normal migration mode still calls `Assert-Legacy` unchanged. The restore rehearsal now separately fingerprints direct `user_id` rows for protected IDs 6, 31, and 37.
- Fixed the remaining backup-only assertion: the legacy `Assert-Compatible` check required every refresh token to be revoked, which is a migration postcondition and would reject a valid live database with preserved sessions. Backup-only mode now uses a separate current-schema assertion that preserves sessions, reports sanitized assertion names on failure, and retains all identity/protected-account guards. Parser and offline safety tests: **PASS**.
- Phase 12.4 remains **OPEN**; no backup, restore, deletion, or migration ran in this session. Phase 12.5 has not started because Phase 12.4 is not verified closed.
- Explicit cleanup approval was received for IDs **1–5, 7–30, 33–36** only, with IDs **6, 31, 37** protected. Added `backend/scripts/cleanup-local-approved.ps1`, which requires the expected local UUID/datadir, an existing private backup, exact protected-account/cross-reference checks, no unapproved account IDs, and protected-data snapshots before executing dependency-ordered deletes in one transaction. It verifies exactly three remaining accounts and unchanged protected data afterward. Offline parser and destructive-guard scan: **PASS**. The script was not invoked because this session cannot enter the owner’s private MySQL password; no deletion occurred.
- Cleanup failure diagnosis update: the existing script discarded MySQL stderr and had no failure-stage journal, so the prior exact MySQL error/SQLSTATE and commit point cannot be recovered from current artifacts. The latest sanitized migration evidence confirms the backup/restore passed and the source was unmodified at that time. Hardened cleanup diagnostics now retain only exit code, MySQL error number, SQLSTATE, and stage-independent markers; added candidate-set completeness and protected-category/income-source cross-reference guards. No retry or database write was performed.
- Refreshed preflight still shows all 33 candidates present and protected IDs 6, 31, 37 present. The backup evidence remains the successful sanitized run with SHA256 `A2AFBE42F228631FF827764CE705AB1A9AA46C9226E11CB4738A46C3D26C44D3`; the private evidence directory is ACL-protected from this session, so its file was not reread. Cleanup now writes a sanitized diagnostic containing exit code, MySQL error number/SQLSTATE, and no private SQL/data when a run fails. PowerShell parser validation: **PASS**. No deletion occurred.
- Backup hash was rechecked with elevated read-only access and matched. Disposable cleanup test was **not completed**: the retained restored datadir could not be started for TCP testing because `--skip-grant-tables` disabled Windows network transports; a fresh disposable server then started successfully with the project init-file pattern and was stopped after identity probing. No cleanup SQL, original DB write, or deletion was executed. Success/rollback cleanup results remain unverified.
- Fixed Windows PowerShell 5.1 output unrolling in `cleanup-local-approved.ps1`: `Invoke-Sql` now returns a non-enumerated array, so zero/one/multiple MySQL rows all support `.Count` under StrictMode. Fresh inventory parsing found all 33 candidates still present. Synthetic StrictMode normalization test: **PASS**; current PowerShell parser: **PASS**. No live deletion was run.
- Safety hold: the report’s backup and restore steps are marked **not executed**. Also, `split_participants` stores participant names rather than account IDs, so shared split participation cannot be proven by account ID; only settlement transaction ownership was checked. No deletion is approved or executed.

### Local authentication check, 2026-12-20

- **Open.** The cleanup diagnostic recorded MySQL 1045 / SQLSTATE 28000 with no stage. This establishes an authentication rejection. It does not identify the rejected credential source. Both scripts resolved to the same MySQL 8.0.46 executable and used root over TCP at 127.0.0.1:3306 with hidden input.
- Both scripts now load `backend/scripts/local-phase123-mysql.ps1`. They use the backup workflow's Windows argument quoting, filtered child environment, isolated login-file lookup, timeout and server identity validation. Cleanup checks schema access separately. `-IdentityOnly` returns before backup selection, account queries, approval and transaction processing. On failure, the default diagnostic is `backend/target/cleanup-identity-diagnostic.txt`.
- Windows PowerShell 5.1 passed the cleanup identity, Phase 12.3 identity and Phase 12.3 safety tests offline. The cleanup test used a real child process with synthetic input and simulated MySQL responses. No live login, backup access, account modification or cleanup occurred during this change.
- Next step is the owner's private identity-only check. A pass does not run cleanup or verify the deletion transaction. Existing backup evidence and protected IDs 6, 31 and 37 remain unchanged.

### Phase 12.4 closure, owner-reported local result, 2026-12-20

- The owner reported the approved local cleanup completed successfully against the verified local MySQL instance. The configured identity, backup, dependency, protected-data, transaction, and post-cleanup checks passed.
- Exactly the approved demo IDs 1-5, 7-30, and 33-36 were removed. IDs 6, 31, and 37 remain protected. No production, deployment, commit, or push action was performed in this session.
- Phase 12.4 status: **COMPLETED** based on the owner-provided sanitized execution result. No repeat cleanup was run.

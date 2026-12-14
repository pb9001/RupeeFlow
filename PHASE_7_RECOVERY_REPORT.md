# Phase 7 Recovery Report

Audit date: 2026-12-14

This report is based on the current worktree, source inspection, Git diffs, and the validation commands described below. No implementation changes were made. The audit stopped after creating this report.

## 1. Existing Codex changes

The worktree contains one coherent but broad set of Phase 7 changes plus the earlier Phase 7.2 Admin Portal redesign:

- Replaced the old JSON-only refresh-token flow with stable refresh-session rows that own a rotating refresh secret.
- Added a browser cookie session controller and cookie-based login/register/refresh/logout contract.
- Bound JWT access tokens to refresh-session and user IDs and made the JWT filter validate both against active database state.
- Added inactivation revocation and administrator-account protections.
- Preserved the original JSON authentication endpoints and expanded server-side CORS and security configuration.
- Added browser-session persistence and cross-tab coordination in the frontend.
- Completed or updated the Admin Portal redesign and integration surfaces.
- Added and expanded QA coverage for authentication, concurrent refresh rotation, deactivation, PDF/CSV reports, browser cookies, administrator routes, categories, and finance workflows.
- Updated multiple backend DTOs and services for category integrity and profile/report behavior.

The `PHASE_7_2_PROGRESS.md` file documents the separately completed Admin Portal redesign. It states that live owner-assisted browser verification was pending. Its source findings and the live-verification statements should be treated as separate evidence levels.

## 2. Completed implementations

The following are verified by source inspection and/or automated tests:

- A refresh-token row now has a stable database ID, is rotated in place, and is addressed by a SHA-256 hash of the presented refresh secret.
- Registration and login create a refresh-session row and JWT containing `uid` and `sid` claims.
- Refresh rotates the stored secret in place; reusing an already rotated or revoked secret fails.
- Logout revokes the matching refresh row.
- Password change and password reset revoke all active refresh rows for the user.
- Deactivation revokes all active refresh rows and JWT requests require the session row and account to remain active.
- JSON and browser authentication contracts coexist.
- The browser endpoint returns access-token data but does not return the refresh secret in the JSON body.
- The browser cookie is HttpOnly, uses SameSite=Strict, and is scoped to `/api/auth/browser`.
- Browser refresh/logout/login/register use an explicit `X-RupeeFlow-Session: 1` header and Web-origin CORS configuration.
- Frontend startup attempts cookie-based browser-session restoration.
- Frontend API calls automatically refresh and retry eligible 401 responses.
- Cross-tab login/logout coordination uses `BroadcastChannel`.
- Administrator endpoints require `ROLE_ADMIN` in both Spring Security matching and controller/method protections.
- USER access to administrator endpoints is denied.
- Administrator status changes protect administrator rows, and account deactivation revokes sessions.
- Email changes remain blocked because ownership verification is unavailable; the USER and ADMIN profile UI presents email read-only.
- The PDF and CSV reporting assertions pass in the H2 QA suite.
- The approved Admin Portal shell and page redesign remain present and compiles.

## 3. Partially completed implementations

- Persistent browser login is implemented at source level, but its live browser behavior has not been verified by this audit. Source restoration is complete, while physical cross-browser and deployment verification remains owner work.
- The browser cookie configuration is deployment-sensitive. `application.properties` sets `rupeeflow.browser.secure=true`, while `application-local.properties` sets it to `false`; the local file is not known to be activated in the running configuration.
- Frontend cross-tab login coordination reloads another tab instead of independently loading the new session; this is intentional reconciliation but not a full live-browser verification.
- Frontend deactivation/logout handling is implemented, but a live browser matrix for revocation and restoration is not present in the evidence.
- Health reporting remains a static application status plus timestamp and does not perform a real database health probe.
- `PHASE_7_2_PROGRESS.md` contains detailed browser fixture verification, but the live provisioned-account owner checks listed by that document remain pending.

## 4. Unimplemented requirements

No approved requirement was restarted or implemented during this audit.

Based on source and existing documentation:

- Live browser persistence, cross-tab behavior, and sign-out revocation still need end-to-end owner verification.
- Verified-email ownership is not implemented; email remains read-only as documented.
- Real database health probing is not implemented.
- A live deployment cookie policy has not been verified.
- Live owner verification of the provisioned ADMIN portal and real disposable USER deactivation/reactivation remains pending.

## 5. Compilation and test results

### Maven

- Initially ran against Java 24 because no Java 21 runtime was initially installed.
- Java 21.0.13.1 was then installed as Microsoft Build of OpenJDK 21.
- Maven rerun under Java 21: `BUILD SUCCESS`.
- Tests run: 20.
- Failures: 0.
- Errors: 0.
- Skipped: 0.
- Breakdown:
  - `BackendApplicationTests`: 1 passing.
  - `BackendQaTests`: 15 passing.
  - `JwtServiceTests`: 3 passing.
  - `TokenHashTests`: 1 passing.

The suite includes the PDF text-extraction assertion and it passed under Java 21 and H2. The PDF-content assertion failure reported previously is therefore not reproduced in the current source state.

### Frontend

- `npm run lint`: passed.
- `npm run build`: passed; Vite built the production assets.

### Git

- `git diff --check`: passed. Git emitted working-copy LF-to-CRLF notices only.

## 6. Confirmed bugs

No unresolved compilation or automated-test bug was found.

- No missing imports or compilation errors are present in the current source.
- No TODO/FIXME or unsupported implementation marker was found in backend/main or frontend/source files.
- The PDF text assertion that was previously reported is currently passing and should not be weakened or removed.

The following are source-level concerns rather than reproduced runtime failures:

- Secure-cookie behavior is not environment-configurable in the main property file. `rupeeflow.browser.secure=true` is hard-coded, while HTTP local development relies on a local property that may not be activated.
- The browser cookie test manually supplies the cookie and does not prove that a real browser stores and sends the cookie over the configured origin/scheme.
- The backend health endpoint reports static status and a server timestamp but not an actual database probe.

## 7. Security concerns

### Verified protections

- Refresh secrets are stored only as SHA-256 hashes.
- Access JWTs are cryptographically signed and include session/user identity claims.
- JWT authentication rejects a token if the session row is revoked, expired, or its owner account is inactive.
- Browser cookies are HttpOnly, Strict same-site, and limited to browser-auth paths.
- Cross-origin cookie access is restricted to `TRUSTED_FRONTEND_ORIGIN`.
- Administrator routes and status operations are protected by both HTTP authorization and method/controller-level checks.
- Administrator rows cannot be deactivated or deleted, and an administrator cannot delete their own account.
- Password change/reset revoke refresh sessions.

### Source-level concerns and assumptions

- The browser endpoint relies on a custom header plus CORS origin policy rather than a complete CSRF token mechanism. It is a reasonable browser-only protection for the current CORS design, but this should be security-reviewed before production exposure. This is a verified implementation detail, not evidence of an exploited vulnerability.
- If `rupeeflow.browser.secure=true` is used with an HTTP origin, real browsers may reject the cookie; the current local profile does not appear to be activated automatically.
- The refresh cookie is only one row secret; possession of both the access token and cookie is not required for ordinary bearer API calls. Access is still limited to the access-token lifetime and valid session row.
- In-memory access-token state is lost on reload; persistence relies on the HttpOnly cookie and `/api/auth/browser/refresh`.
- JWT role claim changes are not allowed by the filter unless they match the current database role.

## 8. Modified and newly created files

### Modified backend files

- `backend/src/main/java/com/rupeeflow/backend/config/SecurityConfig.java`
- `backend/src/main/java/com/rupeeflow/backend/controller/AdminController.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/request/AdvancedDtos.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/request/CoreDtos.java`
- `backend/src/main/java/com/rupeeflow/backend/dto/response/AuthResponse.java`
- `backend/src/main/java/com/rupeeflow/backend/repository/RecurringBillRepository.java`
- `backend/src/main/java/com/rupeeflow/backend/repository/RefreshTokenRepository.java`
- `backend/src/main/java/com/rupeeflow/backend/repository/UserRepository.java`
- `backend/src/main/java/com/rupeeflow/backend/security/JwtAuthenticationFilter.java`
- `backend/src/main/java/com/rupeeflow/backend/security/JwtService.java`
- `backend/src/main/java/com/rupeeflow/backend/service/AdvancedFinancialService.java`
- `backend/src/main/java/com/rupeeflow/backend/service/AnalyticsAndReportService.java`
- `backend/src/main/java/com/rupeeflow/backend/service/AuthService.java`
- `backend/src/main/java/com/rupeeflow/backend/service/CategoryAndTransactionService.java`
- `backend/src/main/java/com/rupeeflow/backend/service/UserAndProfileService.java`
- `backend/src/main/resources/application.properties`
- `backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java`
- `backend/src/test/java/com/rupeeflow/backend/security/JwtServiceTests.java`

### New backend files

- `backend/src/main/java/com/rupeeflow/backend/controller/BrowserSessionController.java`
- `backend/src/main/java/com/rupeeflow/backend/service/AdminAccountService.java`

### Modified frontend files

- `frontend/src/components/common/ConfirmDialog.jsx`
- `frontend/src/components/navigation/NotificationBell.jsx`
- `frontend/src/context/AuthContext.jsx`
- `frontend/src/layouts/AdminLayout.jsx`
- `frontend/src/pages/admin/AdminCategoriesPage.jsx`
- `frontend/src/pages/admin/AdminDashboardPage.jsx`
- `frontend/src/pages/admin/AdminHealthPage.jsx`
- `frontend/src/pages/admin/AdminProfilePage.jsx`
- `frontend/src/pages/admin/AdminStatisticsPage.jsx`
- `frontend/src/pages/admin/AdminUsersPage.jsx`
- `frontend/src/pages/user/allowance/AllowancePage.jsx`
- `frontend/src/pages/user/analytics/AnalyticsPage.jsx`
- `frontend/src/pages/user/notifications/NotificationsPage.jsx`
- `frontend/src/pages/user/profile/ProfilePage.jsx`
- `frontend/src/pages/user/settings/SettingsPage.jsx`
- `frontend/src/pages/user/transactions/TransactionsPage.jsx`
- `frontend/src/routes/AppRoutes.jsx`
- `frontend/src/services/adminApi.js`
- `frontend/src/services/api.js`
- `frontend/src/services/authApi.js`
- `frontend/src/services/notificationApi.js`
- `frontend/src/services/transactionApi.js`
- `frontend/src/styles/admin.css`

### New frontend files

- `frontend/src/hooks/useAdminMutation.js`
- `frontend/src/hooks/useNotifications.js`
- `frontend/src/pages/admin/AdminPanels.jsx`

### New documentation and untracked worktree entries

- `PHASE_7_2_PROGRESS.md`
- `r`

The `r` entry is untracked and its provenance is not established by source or Git history. It was not inspected as a source artifact beyond identifying it as a text file; no implementation action was taken on it.

## 9. Required next steps

Before implementation resumes, the project owner should decide the priority and scope of:

1. Live browser verification of login, reload, refresh, logout, cross-tab logout, and session restoration.
2. Verification of secure-cookie behavior in the actual HTTP/HTTPS deployment, with an environment-configurable cookie setting.
3. Live ADMIN and USER role matrices against the running backend.
4. Live disposable-account deactivation/reactivation tests.
5. Confirmation of the PDF export in the real deployment, despite the passing H2 text assertion.
6. Security review of browser-cookie CSRF/CORS handling.
7. Owner verification of the preserved Admin Portal design.

No database schema, personal account, or financial-record change was made during the audit.

## 10. Recommended implementation order

When implementation is authorized:

1. Stabilize browser cookie configuration for real HTTP/HTTPS environments and verify cookie storage in the target browser.
2. Add live persistent-session tests across reload and cross-tab logout/refresh races.
3. Resolve or document any browser cookie/CSRF issue found in live testing.
4. Add real database health checking only if it is within the approved Phase 7 requirement.
5. Perform a focused PDF output review if live export differs from H2 output.
6. Re-run the Maven suite, frontend lint/build, and `git diff --check` after each implementation batch.

The audit makes no assumption that live browser behavior is complete merely because unit and QA tests pass.

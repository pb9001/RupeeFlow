# Phase 7 Batch 2 — Backend Security Hardening Report

Audit and implementation date: 2026-12-14

This batch hardened only backend security and security coverage. It did not redesign authentication, change the database schema, modify personal accounts or financial records, change the Admin Portal UI, or implement new persistent-login frontend features.

## 1. Security features already implemented by Codex

The following features were present before this batch and were preserved:

- Stable refresh-session row IDs with in-place refresh-secret rotation.
- Refresh secrets stored as SHA-256 hashes rather than raw values.
- JWT access claims for user ID and refresh-session ID.
- JWT filter validation against the refresh-session row, account, role, and account status.
- Account deactivation revocation of active refresh sessions.
- Password change and password reset revocation of active refresh sessions.
- Logout ownership validation for JSON authentication.
- Browser HttpOnly/SameSite=Strict refresh cookie with cookie-path scoping.
- CORS restricted to the configured trusted frontend origin.
- Browser authentication custom-header protection and credentialed CORS support.
- Administrator-only HTTP and method/controller authorization.
- Administrator and ordinary-user status handling.
- Read-only email handling in backend profile updates.
- BCrypt password encoding.
- Rejection of inactive-account login.
- Rejection of revoked, expired, and rotated refresh secrets.
- Concurrent refresh and concurrent account-deactivation coverage.

These implementations were not rewritten.

## 2. Confirmed remaining security issues

### Confirmed defect in existing configuration

- The browser cookie secure flag was previously hard-coded as `true`. This could prevent or complicate browser cookie use in a local HTTP deployment. The setting is now environment-configurable.

### Verified implementation limitations requiring live validation

- Browser cookie acceptance and refresh behavior have not been proven on a real browser deployment by this source audit.
- The final HTTPS/HTTP cookie setting must be supplied by deployment environment variables.
- Live cross-tab logout and real reload behavior still require browser verification.
- Health endpoint behavior remains outside backend session-security scope and is not a database probe.

No confirmed role-escalation, email-bypass, refresh-restoration, or administrator-protection defect was found in the source or tests.

## 3. Fixes implemented

### Deployment cookie security

Updated [application.properties](/E:/RupeeFlow/backend/src/main/resources/application.properties):

- Added `rupeeflow.browser.secure=${BROWSER_COOKIE_SECURE:false}`.
- HTTP/local deployments can remain compatible by default.
- Production HTTPS deployments can set `BROWSER_COOKIE_SECURE=true`.
- The trusted-origin setting remains separate and configurable.

Updated [BackendQaTests.java](/E:/RupeeFlow/backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java) to set `rupeeflow.browser.secure=true` explicitly for the browser-cookie test. This preserves the existing assertion that production-style responses include `Secure`.

### Security test strengthening

The existing administrator and profile test was strengthened to cover:

- Two distinct ADMIN accounts cannot deactivate one another or themselves.
- Ordinary USER registration cannot request ADMIN role or INACTIVE status.
- Extra `role` and `status` fields in a profile update cannot change the account role/status.
- Profile name updates remain supported.
- Email changes remain blocked.
- The password hash is not plaintext and is bcrypt-verifiable.
- Password changes replace the BCrypt hash and revoke old access/refresh credentials.

No new database migration or dependency was introduced.

## 4. Administrator protection results

Verified by source inspection and H2 QA tests:

- USER requests to `/api/admin/**` return HTTP 403.
- The self-administrator deactivation request is rejected.
- An administrator cannot deactivate or reactivate another administrator.
- Ordinary USER accounts can be deactivated and reactivated by an authorized administrator.
- `Role` and `AccountStatus` are not accepted as account changes in registration or profile payloads.
- Account deletion is rejected for administrator accounts.
- Registration and profile DTOs do not expose role or status fields for a caller to submit.

The test suite also contains a two-administrator matrix that verifies neither administrator account can change the other ADMIN status.

## 5. Account and session security results

Verified by source inspection and tests:

- Inactive accounts cannot log in.
- Access tokens become unusable after account deactivation.
- Refresh and browser refresh reject revoked rows.
- Expired refresh rows are rejected.
- Reactivated accounts require a fresh login.
- Old access tokens remain rejected after reactivation.
- Old refresh secrets remain revoked after reactivation.
- Password changes revoke all refresh sessions.
- Password resets revoke all refresh sessions.
- Concurrent refresh requests permit only one replacement.
- Concurrent deactivation and refresh do not allow the replacement token to remain valid.
- Status changes and refresh revocation execute in transactional backend operations.

The stable refresh-session row ID approach was preserved. Rotating the token hash on the same row cannot restore a revoked row because the row's `revokedAt` state remains checked and revoked rows are not made valid by a later hash rotation.

## 6. Password and logout verification

Verified:

- Current passwords are compared with BCrypt.
- Wrong current-password requests return HTTP 400.
- Password hashes are stored by the BCrypt encoder.
- Password changes revoke all active refresh rows.
- Old access tokens are rejected after password change.
- Old refresh tokens are rejected after password change.
- JSON logout verifies refresh-secret ownership against the authenticated email.
- Browser logout revokes the cookie-identifying refresh row.
- Browser logout clears the refresh cookie with `Max-Age=0`.
- Reusing an already revoked JSON refresh token fails.

## 7. Existing and newly added test results

### Existing test coverage

- `BackendApplicationTests`: 1 passed.
- `BackendQaTests`: 15 passed.
- `JwtServiceTests`: 3 passed.
- `TokenHashTests`: 1 passed.

Complete Maven suite: 20 tests, 0 failures, 0 errors, 0 skipped.

The suite was run with Microsoft OpenJDK 21.0.13.1.

### New or strengthened coverage

No unrelated tests or assertions were weakened. The existing `protectedAdministratorsAndRevokedSessions` QA test was strengthened with:

- A second administrator account.
- Cross-administrator status-change denial.
- Extra profile `role`/`status` payload fields.
- Direct BCrypt hash verification.
- Old-password/new-password hash comparison after password change.

Existing tests already cover concurrent refresh, concurrent deactivation, wrong logout owner, expired tokens, browser cookie flags, CORS, refresh reuse, account reactivation, and PDF text extraction.

### Frontend validation

- `npm run lint`: passed.
- `npm run build`: passed.

### Git validation

- `git diff --check`: passed.
- Git emitted only working-copy line-ending notices.

## 8. Modified files

This batch modified:

- [application.properties](/E:/RupeeFlow/backend/src/main/resources/application.properties)
  - Made browser-cookie `Secure` behavior environment-configurable.
- [BackendQaTests.java](/E:/RupeeFlow/backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java)
  - Strengthened administrator, role-escalation, BCrypt, profile, and reactivation coverage.

No source file was replaced or reset. Existing Codex implementation files and the Admin Portal UI remain intact.

## 9. Remaining limitations

- Live browser cookie behavior remains to be confirmed against the actual frontend origin and HTTPS/HTTP deployment.
- Real browser reload, cross-tab logout, and session restoration are not proven by Maven H2 tests.
- Live physical deactivation/reactivation and administrator role testing still require owner verification.
- The cookie secure flag must be configured correctly for production.
- Health endpoint database probing remains outside this backend-security batch.
- Email verification remains unimplemented by design because no verified-email ownership mechanism exists.

## 10. Whether a backend restart is required

Yes, before live verification.

The running backend must be restarted or reloaded so it reads the new `BROWSER_COOKIE_SECURE` property and its deployment environment value. No running server was restarted during this batch.

## 11. Live verification still required

The project owner or an authorized tester should verify:

- Login, reload, refresh, and logout in a real browser.
- Browser cookie storage under the actual local or HTTPS origin.
- Cross-tab login/logout behavior.
- Live administrator self/status-change restrictions.
- Live ordinary USER deactivation/reactivation.
- Live password change and logout invalidation.
- No old access or refresh credential becomes usable after reactivation.

## 12. Readiness for Batch 3

Backend security hardening is ready to stop at this batch.

The existing stable refresh-session architecture and tested administrator/account/password protections are intact. No Batch 3 work was started.

Owner approval is required before continuing.

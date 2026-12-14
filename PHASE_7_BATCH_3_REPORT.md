# Phase 7 Batch 3 — Persistent Login and JWT Refresh Report

Implementation date: 2026-12-14

This batch reviewed and completed the existing browser session implementation without rewriting the stable refresh-session architecture or the existing JSON/Postman authentication contract. No database schema, paid service, personal account, or financial record was changed.

## 1. Existing authentication implementation

The existing implementation already contained:

- Access tokens in frontend memory.
- HttpOnly, SameSite=Strict refresh cookies.
- Cookie scope limited to `/api/auth/browser`.
- Server-side SHA-256 hashed refresh-secret storage.
- In-place refresh-secret rotation on a stable refresh-session row.
- JWT claims for user ID and session ID.
- Browser and JSON authentication endpoints.
- Axios automatic 401 refresh/retry behavior for safe GET requests.
- Multi-tab coordination using `BroadcastChannel`.
- Protected-route loading and role guards.
- USER onboarding routing.
- Administrator route protection.
- Logout, password-change, deactivation, and reactivation invalidation.

No raw authentication token or password was found in `localStorage`, `sessionStorage`, or IndexedDB. The only frontend `localStorage` use is the theme preference.

## 2. Missing functionality identified

### Confirmed defects

- The browser-cookie `Secure` flag was not environment-configurable and was fixed in Batch 2.
- A network/HTTP refresh failure could unnecessarily terminate an otherwise valid frontend session. This is now distinguished from 401/403 invalidation.
- Browser logout could lose to a concurrent refresh: logout had the stable session ID but did not use it to revoke a replacement secret if the old cookie secret had already been rotated.

### Remaining live-verification items

- AUTHENTICATED USER browser page refresh.
- AUTHENTICATED ADMIN browser page refresh.
- Browser restart/persistent cookie restoration.
- Multiple-tab login/logout behavior with real credentials.
- Access-token expiration while the browser remains open.
- Logout occurring concurrently with refresh in a real browser.
- Actual MySQL integration behavior.

## 3. Changes implemented

### Frontend

Updated [api.js](/E:/RupeeFlow/frontend/src/services/api.js):

- Refresh restoration now treats 401 and 403 as unauthenticated session outcomes.
- Refresh restoration preserves network and server availability errors.
- Axios refresh now ends the frontend session only for 401/403 refresh responses.
- Network, timeout, and 5xx refresh failures no longer erase a valid in-memory session.
- Existing single-refresh coordination remains intact.
- Ambiguous/write requests are not replayed after refresh.
- Existing stale-session checks prevent old refresh/access responses from restoring another session.

### Backend

Updated [AuthService.java](/E:/RupeeFlow/backend/src/main/java/com/rupeeflow/backend/service/AuthService.java):

- Browser logout now revokes by refresh secret where available.
- If refresh rotated the secret first, browser logout falls back to the stable refresh-session ID and revokes that row.
- A mismatched session ID and cookie secret still produces `Browser session changed`.

Updated [BrowserSessionController.java](/E:/RupeeFlow/backend/src/main/java/com/rupeeflow/backend/controller/BrowserSessionController.java):

- Logout responses now include `Cache-Control: no-store`.
- Refresh cookie clearing behavior remains unchanged.

### Configuration and documentation

- Updated [.env.example](/E:/RupeeFlow/.env.example) with `TRUSTED_FRONTEND_ORIGIN` and `BROWSER_COOKIE_SECURE`.
- Updated [API.md](/E:/RupeeFlow/API.md) with browser-auth endpoints and cookie configuration.

## 4. Persistent-login architecture

- Access tokens are held only in JavaScript memory.
- Refresh credentials are sent only through the HttpOnly `rf_refresh` cookie.
- Browser refresh responses expose access token, token type, expiry, and stable session ID; they do not expose the raw refresh secret.
- JSON login/register/refresh/logout retain raw refresh-token fields for Postman.
- Server refresh rows store only the SHA-256 refresh-secret hash.
- Refresh rotates the secret in place while preserving the stable row ID.
- Session restoration calls the browser refresh endpoint and then loads the current account and role.

## 5. Cookie, CORS and CSRF configuration

Verified configuration:

- Cookie path: `/api/auth/browser`.
- HttpOnly: enabled.
- SameSite: `Strict`.
- Secure: environment-configurable with `BROWSER_COOKIE_SECURE`.
- Production HTTPS should set `BROWSER_COOKIE_SECURE=true`.
- Local HTTP development should set `BROWSER_COOKIE_SECURE=false`.
- CORS origin: exact `TRUSTED_FRONTEND_ORIGIN`.
- Credentialed CORS: enabled.
- No wildcard origin is used with credentials.
- Browser POSTs require `X-RupeeFlow-Session: 1`.
- Requests without the custom header are subject to CSRF protection.
- Untrusted origins and missing custom-header simple browser requests are rejected.
- Logout emits `Set-Cookie` with `Max-Age=0`.

## 6. JWT refresh and rotation behavior

- Access-token refresh is coordinated per frontend session.
- Concurrent in-tab refreshes share `current.pending`.
- Axios does not replay financial or administrative writes after refresh.
- Eligible GET, HEAD, and OPTIONS requests may be replayed once.
- Retried 401 responses end the session rather than looping.
- 401/403 refresh outcomes end the session.
- Network, timeout, and 5xx refresh outcomes preserve the session and remain available for a later retry.
- Concurrent refresh requests on the server allow one replacement.
- Revoked, expired, and reused refresh secrets remain invalid.

## 7. Multiple-tab synchronization

The existing implementation uses `BroadcastChannel` for session coordination:

- Login in one tab is announced to other tabs.
- Tabs with a different session reload.
- Logout in one tab is announced to matching tabs.
- Raw access or refresh tokens are never included in broadcasts.
- Browser refresh/logout credential operations share a Web Lock named `rupeeflow-session` where available.

## 8. Logout and session invalidation

Verified and completed behavior:

- Browser logout clears the refresh cookie.
- Browser logout revokes by cookie secret or stable session ID fallback.
- Logout during a concurrent refresh cannot leave the replacement secret valid.
- Password changes revoke all refresh sessions.
- Password resets revoke all refresh sessions.
- Account deactivation revokes refresh sessions.
- Reactivation requires a fresh login.
- Previously revoked access and refresh credentials remain invalid.
- Cross-tab logout updates matching tabs.

## 9. Automated test results

### Maven

Complete Maven suite run with Microsoft OpenJDK 21.0.13.1:

- 21 tests run.
- 16 `BackendQaTests`.
- 1 `BackendApplicationTests`.
- 3 `JwtServiceTests`.
- 1 `TokenHashTests`.
- 0 failures.
- 0 errors.
- 0 skipped.
- Maven result: `BUILD SUCCESS`.

The suite uses H2 in `MySQL` compatibility mode, not an actual MySQL database.

### Newly added H2 coverage

- Browser logout racing refresh.
- Stable-session fallback revocation after refresh rotation.
- Replacement refresh rejection after logout.
- Replacement access-token rejection after logout.

Existing H2 coverage continues to verify:

- Browser cookie flags and browser JSON shape.
- Cross-origin rejection.
- Missing custom-header rejection.
- Concurrent refresh rotation.
- Concurrent deactivation and refresh.
- Revoked and expired refresh tokens.
- Password-change and account-reactivation invalidation.

### Frontend

- `npm run lint`: passed.
- `npm run build`: passed.

### Git

- `git diff --check`: passed.
- Git emitted only LF-to-CRLF working-copy notices.

## 10. Browser verification results

### Simulated browser tests

- H2 HttpClient browser-cookie tests passed.
- Cookie flags, CORS, refresh reuse, logout cookie clearing, and logout/refresh race behavior passed.

### Actual browser test

Using the running frontend and backend:

- Opening `/dashboard` with no session redirected to `/login`.
- Opening `/admin/dashboard` with no session ended on `/login`.
- A session-loading state was briefly visible and unauthorized content was not rendered.
- The browser received an expected 401 refresh attempt for a missing cookie.

No disposable account credentials or existing personal account were used. Actual authenticated USER/ADMIN browser behavior, browser restart, and live MySQL behavior were not verified.

## 11. Modified and newly created files

### Files modified in Batch 3

- [api.js](/E:/RupeeFlow/frontend/src/services/api.js)
- [AuthService.java](/E:/RupeeFlow/backend/src/main/java/com/rupeeflow/backend/service/AuthService.java)
- [BrowserSessionController.java](/E:/RupeeFlow/backend/src/main/java/com/rupeeflow/backend/controller/BrowserSessionController.java)
- [BackendQaTests.java](/E:/RupeeFlow/backend/src/test/java/com/rupeeflow/backend/BackendQaTests.java)
- [.env.example](/E:/RupeeFlow/.env.example)
- [API.md](/E:/RupeeFlow/API.md)

### Report created

- [PHASE_7_BATCH_3_REPORT.md](/E:/RupeeFlow/PHASE_7_BATCH_3_REPORT.md)

No existing Admin Portal or USER page design was redesigned.

## 12. Remaining limitations

- Authenticated browser reload and browser-restart tests require disposable accounts.
- Live cross-tab tests require two real browser tabs.
- Live access-token-expiry testing requires a short test expiration configuration.
- Actual MySQL refresh/session persistence has not been integration-tested.
- Cookie behavior in real HTTPS deployment depends on `BROWSER_COOKIE_SECURE=true`.
- Browser restart persistence depends on a non-session Cookie lifetime and refresh-row expiry.
- Backend and frontend servers should be used from the same configured origin policy.

## 13. Exact backend restart instructions

No server was restarted during this batch.

Before live authenticated verification:

1. Stop the currently running Spring Boot process only if the project owner authorizes restarting it.
2. Set `TRUSTED_FRONTEND_ORIGIN` to the exact frontend origin.
3. Set `BROWSER_COOKIE_SECURE=true` for HTTPS or `false` for local HTTP.
4. Ensure `JWT_SECRET` remains supplied as an environment variable and is unchanged.
5. Start the backend from [backend/](/E:/RupeeFlow/backend) using Java 21.
6. Verify `/api/health` is reachable.
7. Restart or reload the Vite frontend if environment variables changed.

Example local PowerShell environment:

```powershell
$env:TRUSTED_FRONTEND_ORIGIN="http://localhost:5173"
$env:BROWSER_COOKIE_SECURE="false"
```

Example production-style environment:

```powershell
$env:TRUSTED_FRONTEND_ORIGIN="https://app.example"
$env:BROWSER_COOKIE_SECURE="true"
```

Do not use a sample or public secret as the JWT secret.

## 14. Owner-assisted live verification checklist

Using disposable accounts only:

- Sign in as USER and refresh `/dashboard`.
- Sign in as USER and open a second tab.
- Complete onboarding and verify authorized routes.
- Verify incomplete onboarding redirects to onboarding.
- Sign in as ADMIN and refresh `/admin/dashboard`.
- Open a USER session and attempt an ADMIN route.
- Open a second tab and sign out from one tab.
- Change a disposable password and verify old credentials stop working.
- Deactivate a disposable USER and verify browser refresh fails.
- Reactivate the USER and verify old access/refresh credentials remain invalid.
- Freshly sign in after reactivation.
- Verify refresh cookie is absent from JavaScript/storage inspection.
- Verify `Secure` and `SameSite=Strict` in HTTPS mode.
- Verify logout clears the cookie and redirects to login.
- Test one access-token expiry cycle.
- Test logout while refresh is in flight.

## 15. Readiness for Batch 4

Batch 3 implementation and simulated verification are complete. No Batch 4 work was started.

Owner approval is required before live MySQL verification or Batch 4 continuation.

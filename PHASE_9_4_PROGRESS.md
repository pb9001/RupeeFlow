# Phase 9.4 — Authentication and security testing

**Closed on 16 December 2026 for the tested application and configurations.** One browser logout authorization defect was fixed. The final backend run passed 40 tests with zero failures, errors or skips. The owner-started backend remained available on 8081. Additional expenditure was INR 0.

## Finding and regression

During refresh rotation, browser logout can receive a cookie whose value has just been replaced. Code review found that the fallback could revoke a session based on a caller-supplied session ID without verifying ownership. The consequence was unauthorized sign-out. The browser now supplies its in-memory access token on logout. The stale-cookie fallback verifies its signature, expiration and matching session ID, then scopes revocation to the signed owner and session. Ordinary logout still accepts the current HttpOnly cookie.

The HTTP regression rotated a disposable session, checked that a stale-cookie logout without ownership proof received 401, and confirmed that the account remained accessible. The existing concurrent rotation/logout test now supplies the session proof and checks that the replacement session is revoked. Both passed in the final backend suite.

## Coverage and evidence

| Area | Checks and results |
|---|---|
| JWTs | Signed-token round trip, key-length guard, wrong signing key, malformed token and expiry passed. A new test changed a signature byte's encoded representation and verified rejection. The request filter requires session and user claims, expiry, an active database principal and a matching current role. |
| Sessions | Login, refresh rotation, reuse rejection, concurrent rotation, expired refresh, logout and revoked access passed. Phase 9.3 supplied prior authenticated browser navigation, reload and sign-out evidence. |
| Passwords and recovery | New checks verified two independently salted BCrypt hashes for the same disposable password and successful password matching. Password-change tests rejected the old login. Recovery returned the same public response for known and unknown emails. Tests checked expired, used and valid reset tokens. Source review confirmed hashing of refresh and reset tokens before storage. |
| Authorization | USER/ADMIN boundaries, protected administrators, account status changes and session invalidation passed. Existing cross-owner tests cover categories, financial records, reports and settlement data. Live anonymous requests to /api/users/me and /api/admin/health returned 401. |
| SQL, rendering and validation | Reviewed owner-scoped repository methods and parameter-bound transaction search. A new HTTP test persisted an apostrophe and inert angle-bracket text in a fixture name, retrieved it unchanged and rejected a blank name. A separate render of the real React Field component encoded markup in its label, value and error message. Transaction descriptions use JSX text interpolation. The frontend source scan found no raw HTML insertion sink in the searched patterns. |
| CORS, CSRF and cookies | Automated HTTP checks covered the trusted preflight, denied origin, missing session header, refresh-cookie rotation, cookie clearing, HttpOnly, Secure, SameSite=Strict and scoped path. The browser response omitted the refresh secret. Live loopback refresh returned 403 without the required header and 401 with the header and no cookie. |
| Sensitive data | The account response omitted password, password hash and refresh token. Browser access tokens are held in memory. A workspace scan for private key headers, selected provider tokens and serialized JWTs found one pre-existing negative-test JWT in the explicitly labeled bad-signature QA fixture. The scan printed no token values. |
| Dependencies and build | Frontend lint and production build passed. Full and production-only npm audits reported zero vulnerabilities. The resolved Maven compile/runtime inventory returned 91 coordinates. The OSV batch advisory query returned a result for each with no advisory IDs. Git whitespace checks passed. |

## Isolation, cleanup and limitations

Live checks used the existing isolated 8081 API and made no persistent writes. The final automated backend suite used its configured ephemeral H2 databases and UUID-named disposable accounts. The test JVM exited successfully, ending those databases. Phase 9.4 created zero persistent MySQL fixture identities. Phase 9.3's owner-confirmed post-commit zero count remains the last physical MySQL cleanup evidence. A fresh filesystem check found zero recovery DPAPI files in the Phase 9.3 fixture directory.

The changed logout code was exercised by the rebuilt integration-test server. Deployment or reload of the owner-started JVM was not verified. The secure-cookie assertion used the HTTPS-style configuration. Production must set BROWSER_COOKIE_SECURE=true and configure its trusted origin. Password recovery tests covered the backend token lifecycle, not delivery through an email provider. SQL and rendering coverage consisted of source review and inert-data checks. Dependency results reflect the advisories available at query time. No normal database access, commits, pushes or Phase 9.5 work occurred.

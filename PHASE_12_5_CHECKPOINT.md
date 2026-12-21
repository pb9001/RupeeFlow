# Phase 12.5 Checkpoint

Status: **COMPLETED** (owner decision: retain temporary local USER ID 38)

## Baseline

Phase 12.4 was closed from the owner-provided sanitized result: local MySQL cleanup removed only the approved demo IDs and preserved IDs 6, 31, and 37. No production system was accessed.

## Implemented

- Added Spring Boot mail support with all SMTP settings externalized through environment variables.
- Added a dedicated password-reset mail service. It sends a plain-text RupeeFlow reset message with an expiring, single-use link and never logs the raw token or credentials.
- Reset tokens now use cryptographically secure random bytes, remain hashed at rest, expire, and invalidate all outstanding tokens after a successful USER reset.
- Public recovery is USER-only; an ADMIN role request is a neutral no-op, and reset tokens cannot reset an ADMIN account.
- Existing password encoding, per-account refresh-session revocation, role-aware lookup, and generic recovery messaging remain in place.
- Reset links are consumed by the existing frontend reset route through the `token` query parameter. The manual token field remains available for local testing.

## Configuration

Required only for real delivery: `MAIL_ENABLED=true`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, and `FRONTEND_BASE_URL`. Values must be supplied privately through the process environment; none are stored in Git. The default is disabled.

## Verification

- Backend Maven tests: **53/53 PASS**, 0 failures, 0 errors, 0 skipped (owner-run local verification).
- Frontend lint: **PASS**; frontend build: **PASS**.
- Real Gmail SMTP delivery: **PASS**.
- Password-reset flow: **PASS**; login with new password: **PASS**; reset-token reuse rejection: **PASS**.
- SMTP credentials were session-only and are intentionally not recorded here.
- Latest owner-provided read-only local account check: IDs 6 (USER, ACTIVE), 31 (USER, INACTIVE), 37 (ADMIN, ACTIVE), and 38 (USER, INACTIVE); no other user IDs. Protected IDs 6, 31, and 37 remain protected. This check did not establish final financial-data or orphan status.

## Closure decision

The owner intentionally retains temporary local USER ID 38, created for the Phase 12.5 real-email smoke test. Its cleanup is no longer a Phase 12.5 blocker. The dedicated cleanup utility did not report PASS; no deletion is claimed. No further cleanup or database checks are requested. Phase 12.5 is **COMPLETED** by owner decision.

Next: Phase 12.6, Vercel frontend deployment planning. Production and deployment remain untouched; no commit or push has been performed.

## Phase 12.6 — Vercel frontend deployment preparation

- Added `frontend/vercel.json` with the Render `/api/:path*` proxy rewrite before the `/index.html` SPA fallback. This covers direct React Router visits to `/reset-password`, login/auth pages, and protected dashboard routes; client-side session guards still apply.
- Production API configuration remains `VITE_API_BASE_URL=/api`. No Render API origin is embedded in production frontend JavaScript. The only hardcoded localhost health call is in the development-only showcase route.
- Frontend `npm run lint`: **PASS**. Frontend `npm run build`: **PASS**.
- Deployment has not been performed. Render environment, production database, accounts, and data remain untouched. No commit or push was performed.
- Vercel project settings: root directory `frontend`, Vite framework, build command `npm run build`, output directory `dist`; set `VITE_API_BASE_URL=/api`.
- After obtaining the Vercel URL, plan to set Render `TRUSTED_FRONTEND_ORIGIN` and `FRONTEND_BASE_URL` to its exact HTTPS origin before end-to-end live authentication and password-reset checks.

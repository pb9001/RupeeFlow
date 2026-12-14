# Phase 7.2 — Admin portal redesign

Implemented on 14 December 2026. The frontend redesign is ready for owner review. Authenticated integration checks against the running Spring Boot instance are pending owner-assisted verification.

## Findings and synchronization causes

- The admin routes were children of AuthLayout. Its split-screen artwork, second theme control, Home link and 32rem form panel enclosed the entire admin sidebar and content. PublicNavbar already belonged to PublicLayout. The visible extra navigation came from AuthLayout.
- The sidebar's grid navigation filled its available height and stretched links into tall rows. Profile controls appeared in both the sidebar and header. Desktop grid tracks were sized for a full workspace inside the restricted sign-in panel.
- Dashboard and statistics combined independent reads in Promise.all. One failure hid all results. Their retry handlers left the previous error in state even after successful reads.
- Page-specific fetching and refresh functions had no shared mutation revision. Navigation normally remounted pages and fetched data, but an in-flight write completing during navigation could leave the destination with an older snapshot.
- Read and write errors shared state. An archive failure could be invisible inside the dialog, and a previous form error could appear on a later edit. Profile saving called restore(), which switched the entire session to its loading screen and consumed account-reload errors.
- All default categories displayed the same icon. Opening an edit form with an existing icon or color outside the old palette could silently substitute a different value.

## Workspace and pages

The shell uses RupeeFlow's existing logo, Inter and Plus Jakarta Sans, Lucide icons, theme tokens, cards, controls and dialogs. It provides a sticky desktop rail, compact mode, modal mobile drawer, breadcrumb, keyboard skip link, theme control and a single header account menu. The admin root opens the dashboard. Dark is the default and the existing preference persists.

| Page | Implemented behavior |
| --- | --- |
| Dashboard | Registered accounts, active defaults and all-time transaction counts from the dashboard endpoint. Account status, application health and quick management links render independently. |
| Manage users | Responsive account directory, name/email search, role/status filters, account badges, confirmation, protected accounts and inline failure feedback. |
| Default categories | Search and income/expense filters, stored icon and color, reusable create/edit form and archive confirmation. Editing retains the category type. Archiving calls the existing soft-archive operation. |
| Platform statistics | Three backend totals and a Recharts donut with accessible text counts from the entire unpaginated admin user list. Empty account lists show zero counts. |
| System health | Server-reported application status, server-local timestamp, manual refresh and recoverable errors. The API's database field reports configuration only. |
| My profile | Name, email, role, status, name editing, password change, theme preference and sign-out. The successful update response refreshes AuthContext and header initials. Password changes lead back to sign-in. |

## Integration and security

Admin reads pass the existing resource hook's abort signal to Axios. Each mounted resource accepts only its current request generation. A successful write advances the workspace revision and affected screens fetch current backend values. Forms acquire a synchronous submission lock, disable pending actions and show server errors inside the active dialog. Admin writes opt out of the shared client's automatic 401 replay. Refreshes use navigation, mutation completion or explicit retry.

The application uses the existing admin and authenticated account endpoints. Statistics use counts and account metadata. The frontend requests no individual financial records in these pages. Spring Security and the controller both require ADMIN for administration endpoints. The existing backend checks for default-category ownership and soft-archives by clearing the active flag.

**Backend limitations found during review**

- The account update service changes the email and then looks up the account using the original authenticated email inside the same transaction. The portal therefore supports editing the full name and displays the email read-only.
- The frontend protects the current administrator and all administrator rows from status changes. The existing server status handler lacks equivalent target-account protection. Its role check controls who may invoke the handler.
- The JWT filter constructs an authenticated principal without checking the loaded account's enabled flag. Immediate revocation of existing access after deactivation needs separate backend review.
- Health provides application status and a local timestamp without a timezone. There is no database probe. Aggregate and account endpoints are separate reads, so simultaneous external changes can produce different snapshot times.

## Verification performed

| Check | Result |
| --- | --- |
| npm run lint | Passed |
| npm run build | Passed, production assets generated |
| git diff --check | Passed; Git emitted working-copy line-ending notices |
| Running frontend | HTTP 200 on localhost port 5173 |
| Running backend | Unauthenticated GET requests to all five admin read endpoints returned 401 |
| ADMIN browser matrix | Production build in headless Edge with a disposable profile and isolated, in-memory API responses. All 60 combinations below rendered the expected page content with no document-level horizontal overflow or sign-in/public wrapper. |
| Route protection | A fixture USER session was redirected to the access-denied page for each of the six routes. Reviewed the real backend matcher and controller role guard. |

| Width | Dark | Light | Navigation tested |
| --- | --- | --- | --- |
| 320px | 6/6 | 6/6 | Mobile drawer |
| 375px | 6/6 | 6/6 | Mobile drawer |
| 768px | 6/6 | 6/6 | Mobile drawer |
| 1024px | 6/6 | 6/6 | Collapse and expand |
| 1440px | 6/6 | 6/6 | Collapse and expand |

Each width/theme run opened the category form, tabbed to a visibly focused control, checked dialog width and dismissed with Escape. Mobile runs checked drawer focus and selected a destination. Desktop runs exercised sidebar collapse and restoration. Additional fixture checks covered an empty search result, a failed status write with inline error, double confirmation producing one request, successful deactivation reflected in statistics, category creation reflected on the dashboard, editing and archiving, profile name propagation, password mismatch, successful password change followed by sign-out, and recovery from a failed health response.

All browser mutations used disposable fixture records on a loopback test server. The running Spring Boot instance received read-only unauthenticated probes. No stored credentials or tokens were accessed, no dependencies were added and no backend, schema or USER page files were modified.

## Files

| Change | Files |
| --- | --- |
| Workspace | `frontend/src/routes/AppRoutes.jsx`, `frontend/src/layouts/AdminLayout.jsx`, `frontend/src/styles/admin.css` |
| Pages under `frontend/src/pages/admin/` | `AdminDashboardPage.jsx`, `AdminUsersPage.jsx`, `AdminCategoriesPage.jsx`, `AdminStatisticsPage.jsx`, `AdminHealthPage.jsx`, `AdminProfilePage.jsx` |
| New shared admin components and logic | `frontend/src/pages/admin/AdminPanels.jsx`, `frontend/src/hooks/useAdminMutation.js` |
| Integration and dialogs | `frontend/src/services/adminApi.js`, `frontend/src/services/api.js`, `frontend/src/context/AuthContext.jsx`, `frontend/src/components/common/ConfirmDialog.jsx` |
| New report | `PHASE_7_2_PROGRESS.md` |

## Pending owner verification

1. In the provisioned ADMIN session, open each page. Compare the dashboard and statistics totals with the user directory and active default categories. Refresh health and check the timestamp.
2. In a separately signed-in USER session, navigate within the session to an admin route and verify the access-denied screen. Full browser reloads clear this app's in-memory session, so a redirect to sign-in alone cannot confirm USER-role denial.
3. With a disposable USER account, confirm deactivation and activation and compare both status views. With a disposable default category, create, edit and archive it and compare the list and dashboard after each action.
4. With an authorized disposable ADMIN account, edit the name, check the header, change the password, then sign in again. Check logout from the profile and the header separately.
5. Check visual appearance on physical mobile hardware and with a screen reader. The automated Edge run covered layout and keyboard interactions. Live authenticated responses, real credential changes, other browsers and assistive-technology announcements still need owner acceptance.

The working tree is uncommitted. Phase 7.3 awaits owner approval.

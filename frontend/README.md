# React + Vite

## RupeeFlow authentication

Run `npm run dev -- --port 5173 --strictPort` from this directory and open `http://localhost:5173`. The backend allows this browser origin. The development API defaults to `http://localhost:8080/api`. To override it, copy `.env.example` to `.env.local`, set `VITE_API_BASE_URL`, and restart Vite. Production defaults to same-origin `/api`.

Registration signs the new USER in. The frontend reads the account role from `/users/me` and USER onboarding status from `/profile`. The backend enforces API authorization.

Browser authentication stores access tokens only in frontend memory. The rotating refresh secret is sent through the HttpOnly `rf_refresh` cookie and is not exposed to JavaScript or browser storage.
Protected pages restore the browser session through `/api/auth/browser/refresh`. A valid refresh session survives page reload and browser reopening until refresh expiry or revocation.
Multiple tabs coordinate login/logout through `BroadcastChannel`; raw authentication tokens are never broadcast.
The JSON login/register/refresh/logout contract remains available for Postman and does not expose browser cookies.

Password reset requests display a generic acknowledgement. Email delivery is pending configuration, so end-to-end recovery remains pending. The reset form accepts a privately supplied token and sends it in the request body.

## Phase 6.11 frontend quality notes

The application includes protected USER and ADMIN route groups. ADMIN accounts use the dedicated `/admin/*` layout and must not enter personal financial routes. USER accounts cannot access administrator API endpoints or UI routes.

Theme preference is stored under `rupeeflow.theme` in browser local storage. Authentication access and refresh tokens are not stored in local storage.

User routes cover dashboard, transactions, categories, budgets, savings, challenges, allowance, bills, splits, analytics, reports, notifications, profile and settings. The financial route set is lazy-loaded.

Analytics and reports share inclusive date-range presets (last 12 months, current/previous month, current quarter, current year, or custom dates); future dates are rejected. Selected-period income, expenses, savings contributions, trends and category shares are backed by API responses. Cumulative current balances and personalized current-condition insights remain distinct from the selected period. CSV/PDF downloads use the same selected date range; downloads are checked for the expected file signature before being saved.

Run verification with:

```powershell
npm run lint
npm run build
git diff --check
```

The production build is suitable for a static frontend host that can fallback browser routes to `index.html`; the project currently defaults production API calls to same-origin `/api`.

This template provides a minimal setup to get React working in Vite with HMR and some ESLint rules.

Currently, two official plugins are available:

- [@vitejs/plugin-react](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react) uses [Oxc](https://oxc.rs)
- [@vitejs/plugin-react-swc](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react-swc) uses [SWC](https://swc.rs/)

## React Compiler

The React Compiler is not enabled on this template because of its impact on dev & build performances. To add it, see [this documentation](https://react.dev/learn/react-compiler/installation).

## Expanding the ESLint configuration

If you are developing a production application, we recommend using TypeScript with type-aware lint rules enabled. Check out the [TS template](https://github.com/vitejs/vite/tree/main/packages/create-vite/template-react-ts) for information on how to integrate TypeScript and [`typescript-eslint`](https://typescript-eslint.io) in your project.

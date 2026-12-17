# RupeeFlow

RupeeFlow is a secure, same-origin personal finance workspace for tracking cash
flow, planning budgets, building savings habits and understanding financial
activity. Every rupee matters.

Production: [rupeeflow-xl2e.onrender.com](https://rupeeflow-xl2e.onrender.com)

## Features

- JWT authentication with rotating refresh tokens and secure browser cookies
- Income, expenses, categories and dashboard cash-flow summaries
- Budgets, allowance guidance and expected-income comparison
- Savings goals, contributions and savings challenges
- Recurring bills, payment tracking, splits and settlements
- Analytics, personalized deterministic insights, CSV and PDF reports
- Role-restricted administration and owner-scoped financial data
- React SPA deep links, MIME-correct static assets and responsive UI

## Architecture

RupeeFlow is a unified Spring Boot application. The production Docker build
compiles the React/Vite frontend, copies its `dist` output into Spring Boot
static resources, packages the backend as an executable JAR and serves both UI
and `/api` endpoints from one HTTPS origin.

```text
Browser -> React/Vite SPA -> Spring Boot security -> REST controllers
                                      |-> services/repositories -> MySQL
                                      |-> static resources (production bundle)
```

See [ARCHITECTURE.md](ARCHITECTURE.md), [API.md](API.md), and
[DEPLOYMENT.md](DEPLOYMENT.md).

## Technology stack

- Frontend: React 19, Vite, React Router, Axios, Recharts, Lucide
- Backend: Java 21, Spring Boot 4.2, Spring MVC, Spring Security, Spring Data JPA
- Data: MySQL 8.4 in production; isolated H2 for automated tests
- Security: JWT, BCrypt, CSRF protections, credentialed CORS, secure cookies,
  TLS certificate hostname verification
- Delivery: Docker, Render Free web service, Maven Wrapper, npm

## Local development

Requirements: Java 21, Node.js 22+, npm, and MySQL 8 for a local database.

```powershell
git clone https://github.com/pb9001/RupeeFlow.git
cd RupeeFlow
Copy-Item .env.example .env.local
# Set process environment variables securely; do not commit secrets.
cd backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

In another terminal:

```powershell
cd frontend
npm ci
npm run dev
```

The local API is `http://localhost:8080/api`; Vite normally runs at
`http://localhost:5173`. Detailed setup is in [BACKEND_SETUP.md](BACKEND_SETUP.md).

## Verification

Phase 10 completed with 44/44 backend tests, successful frontend lint/build,
11/11 owner-verified live integration workflows, and production smoke checks for
HTTPS, security headers, SPA routes, assets, health and protected APIs.

## Operational limitations

Production Admin provisioning and verification are postponed. Scheduled
reminders are disabled by default because in-process scheduling is unreliable on
Render Free sleeping instances. Cold-start recovery has not been independently
observed as a wake-cycle test. Password recovery email delivery is not configured.

## License

See the repository's existing license and source headers. No license file was
changed during Phase 11.

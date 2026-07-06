# NexusHR — AI-Enabled Enterprise HR & Workforce Intelligence Platform

> Production-grade Java full-stack HR system covering the complete employee lifecycle — onboarding to offboarding — with real-time attendance, automated payroll, performance reviews, and explainable AI-driven workforce insights.

**Zidio Development · Java Full Stack Domain · March 2026 batch**

![Java](https://img.shields.io/badge/Java-21-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-brightgreen) ![React](https://img.shields.io/badge/React-19-blue) ![TypeScript](https://img.shields.io/badge/TypeScript-5-3178c6) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791) ![Docker](https://img.shields.io/badge/Docker-multi--stage-2496ed)

---

## ✨ Features

| Module | Highlights |
| --- | --- |
| 🔐 **Authentication & RBAC** | JWT access + rotating refresh tokens, Argon2 password hashing, 4 roles (Admin / HR / Manager / Employee), method-level authorization |
| 👥 **Employee Lifecycle** | Onboarding with auto-generated credentials & salary structure, profile management, activation, offboarding — full audit trail |
| ⏰ **Attendance** | Check-in/out with late & half-day detection, WFH mode, team and org-wide live views, attendance-rate analytics |
| 🌴 **Leave Management** | Balance tracking per type, working-day calculation, manager/HR approval workflow with real-time notifications |
| 💰 **Payroll** | Monthly payroll runs, progressive tax slabs + PF deductions, payslip generation with printable breakdown |
| 🎯 **Performance** | Goal tracking with progress sliders, 4-competency reviews (star ratings), acknowledgement flow |
| 🧠 **AI Workforce Insights** | Explainable attrition-risk scoring (6 weighted factors), engagement scores, org-wide skill-gap analysis, per-employee recommendations, optional LLM narrative (OpenAI) |
| 🔔 **Notifications** | In-app notification centre + WebSocket (STOMP) push + email (SMTP, simulated when unconfigured) |
| 📊 **Dashboards** | Role-aware dashboards: payroll trends & department distribution (Admin/HR), team overview (Manager), personal stats (Employee) |
| 🌙 **UX** | Dark mode, fully responsive, accessible components |

## 🏗️ Architecture

```
┌─────────────────────┐         ┌──────────────────────────────────┐
│  React 19 + TS      │  HTTPS  │  Spring Boot 3.5 (Java 21)       │
│  Vite · Tailwind 4  ├────────►│  ┌────────┬─────────┬─────────┐  │
│  TanStack Query     │   WS    │  │ auth   │ employee│ leave   │  │
│  Recharts           ├────────►│  ├────────┼─────────┼─────────┤  │
└─────────────────────┘  STOMP  │  │ payroll│ perform.│ ai      │  │
                                │  ├────────┼─────────┼─────────┤  │
                                │  │ attend.│ notif.  │ audit   │  │
                                │  └────────┴─────────┴─────────┘  │
                                │  Spring Security 6 · JPA · Flyway│
                                └───────────────┬──────────────────┘
                                                │
                                     ┌──────────▼─────────┐
                                     │  PostgreSQL 17     │
                                     │  (H2 for local dev)│
                                     └────────────────────┘
```

**Modular monolith**: each domain lives in its own package with entities, repositories, services and controllers — microservice-ready boundaries without the operational overhead.

## 🚀 Quick start

### Option A — Docker Compose (recommended)

```bash
docker compose up --build
# Frontend → http://localhost:3000
# Backend  → http://localhost:8080  (Swagger: /swagger-ui.html)
```

### Option B — Local development

```bash
# Backend (uses embedded H2 in PostgreSQL mode, no DB install needed)
cd backend
./mvnw spring-boot:run          # PORT=8081 if 8080 is busy

# Frontend
cd frontend
npm install
npm run dev                     # http://localhost:5173 (proxies /api to :8081)
```

### Demo accounts (seeded automatically)

| Role | Email | Password |
| --- | --- | --- |
| Admin | `admin@nexushr.dev` | `Admin@123` |
| HR | `hr@nexushr.dev` | `Hr@12345` |
| Manager | `manager@nexushr.dev` | `Manager@1` |
| Employee | `employee@nexushr.dev` | `Employee@1` |

The seeder provisions a realistic organisation: 4 departments, 21 employees, 60 days of attendance, leave balances & pending requests, 3 processed payroll months, goals and performance reviews — so every dashboard is alive on first run.

## 🧠 How the AI insights work

Attrition risk is a weighted, **explainable** composite — every score ships with its factors so HR can act on the *why*:

| Factor | Weight | Signal |
| --- | --- | --- |
| Performance | 25% | Latest review rating |
| Attendance | 20% | 60-day presence rate |
| Compensation position | 20% | Pay vs department average |
| Goal momentum | 15% | Average goal progress |
| Leave pattern | 10% | Approved leaves in last 90 days |
| Tenure | 10% | First-year churn window |

`engagement = Σ(weight × factor)` · `attrition risk = 100 − engagement` · risk ≥ 60 → HIGH.

Skill gaps compare each employee's skills against their department's required-skill profile. If `OPENAI_API_KEY` is set, an LLM writes the executive summary; otherwise a deterministic template is used — **no paid dependency needed to run the demo**.

## 🔒 Security

- Argon2id password hashing (Spring Security defaults)
- Short-lived JWT access tokens + rotating refresh tokens (revoked on use, logout and password change)
- Role-based access control with `@PreAuthorize` on every sensitive endpoint
- Bean-validation on all inputs; JPA/parameterised queries (no SQL injection)
- CORS allow-list via environment config; stateless sessions; CSRF-immune token auth
- Audit log for sensitive operations (logins, payroll runs, leave decisions, offboarding)
- No secrets in the repository — everything via environment variables

## ⚙️ Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | embedded H2 | PostgreSQL connection |
| `JWT_SECRET` | dev value | HMAC signing key (set in production!) |
| `JWT_ACCESS_MINUTES` / `JWT_REFRESH_DAYS` | 30 / 7 | Token lifetimes |
| `CORS_ORIGINS` | localhost | Comma-separated allowed origins |
| `SEED_ENABLED` | true | Seed demo organisation on empty DB |
| `OPENAI_API_KEY` | — | Optional LLM narrative for insights |
| `MAIL_HOST` … | — | Optional SMTP (simulated when empty) |

## 📦 Deployment

- **Docker**: multi-stage builds for both services (non-root runtime user, health checks)
- **Render**: one-click blueprint in [render.yaml](render.yaml) (backend + PostgreSQL)
- **Vercel/Netlify**: deploy `frontend/` with `VITE_API_URL` pointing at the backend
- **Kubernetes**: manifests in [k8s/](k8s/) with HPA auto-scaling, probes, and ingress
- **CI/CD**: GitHub Actions ([.github/workflows/ci.yml](.github/workflows/ci.yml)) — build, test, and Docker image jobs

## 🗂️ Project structure

```
├── backend/
│   └── src/main/java/com/zidio/nexushr/
│       ├── auth/          # JWT, refresh tokens, login/refresh/logout
│       ├── employee/      # lifecycle, departments, RBAC roles
│       ├── attendance/    # check-in/out, analytics
│       ├── leave/         # balances, requests, approval workflow
│       ├── payroll/       # runs, tax engine, payslips
│       ├── performance/   # goals, reviews
│       ├── ai/            # insights engine + optional LLM layer
│       ├── notification/  # in-app + WebSocket + email
│       ├── dashboard/     # role-aware aggregations
│       ├── audit/         # audit trail
│       └── config/        # security, websocket, seeder
├── frontend/
│   └── src/
│       ├── lib/           # axios + token refresh, auth context
│       ├── components/    # layout, UI kit
│       └── pages/         # dashboard, employees, attendance, leaves,
│                          # payroll, performance, AI insights
├── k8s/                   # Kubernetes manifests (HPA, ingress)
├── docker-compose.yml
└── render.yaml
```

## 📖 API documentation

Interactive Swagger UI at `/swagger-ui.html` when the backend is running.

---

*Built for the Zidio Development Java Full-Stack submission · March 2026*

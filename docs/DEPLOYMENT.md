# Deploying the NexusHR live demo

Target: **backend + PostgreSQL on Render (free tier)** and **frontend on Vercel** — both free, both HTTPS, no card required.

## 0. Push to GitHub (once)

```bash
cd D:/rr_pr
git init
git add .
git commit -m "feat: NexusHR - AI-enabled HR & workforce intelligence platform"
# create a repo named nexushr on GitHub first (public), then:
git remote add origin https://github.com/<your-username>/nexushr.git
git branch -M main
git push -u origin main
```

## 1. Backend + DB on Render

1. Sign up at https://render.com with your GitHub account.
2. **New → Blueprint** → select the `nexushr` repo. Render reads [render.yaml](../render.yaml) and creates:
   - `nexushr-backend` (Docker web service, free plan)
   - `nexushr-db` (PostgreSQL, free plan)
3. Wait for the first deploy (~5–8 min: Docker build + Flyway migration + demo seed).
4. Verify: open `https://nexushr-backend-XXXX.onrender.com/actuator/health` → `{"status":"UP"}`.

> Free-tier note: the service sleeps after 15 min idle and cold-starts in ~1 min. Mention this on the demo page or keep it warm with https://uptimerobot.com (free, pings every 5 min).

## 2. Frontend on Vercel

1. Sign up at https://vercel.com with GitHub.
2. **Add New → Project** → import `nexushr` → set **Root Directory = `frontend`** (framework auto-detects Vite).
3. Add environment variable: `VITE_API_URL = https://nexushr-backend-XXXX.onrender.com` (your Render URL, no trailing slash).
4. Deploy → you get `https://nexushr-<something>.vercel.app`.

## 3. Connect them

1. In Render → `nexushr-backend` → Environment → set `CORS_ORIGINS` to your exact Vercel URL (e.g. `https://nexushr.vercel.app`) → save (auto-redeploys).
2. Open the Vercel URL → log in with `admin@nexushr.dev / Admin@123`.

## 4. Smoke test the live demo

- [ ] Login with all four demo accounts
- [ ] Admin dashboard charts render
- [ ] AI Insights page loads (21 employees analyzed)
- [ ] Employee check-in → appears in HR "Organisation today"
- [ ] Leave apply (employee) → approve (manager) → notification appears
- [ ] Payroll: create current-month run → process → payslip opens
- [ ] Mobile: open on your phone

## WebSocket note

Real-time notifications use STOMP at `/ws`. Cross-origin WS from Vercel to Render works since the CORS origin is allow-listed. The app also polls every 30 s as a fallback, so notifications still arrive even if WS is blocked.

# MockMate

[![CI](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-f89820?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6db33f?style=flat-square&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-18-61dafb?style=flat-square&logo=react&logoColor=black)
![TypeScript](https://img.shields.io/badge/TypeScript-3178c6?style=flat-square&logo=typescript&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169e1?style=flat-square&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ed?style=flat-square&logo=docker&logoColor=white)

**Resume-aware AI interview practice for IT students.**
MockMate finds the claims on your resume that you can't defend, and helps you fix them before the real interview.

Built for B.Tech CS, BCA, MCA and fresh-graduate students preparing for campus placements. The HR and Project rounds work for any resume. The Technical and DSA rounds ask computer-science questions, so they fit IT students. Resumes from other fields are untested.

> **Live demo:** https://mockmate-28hd.onrender.com
> It runs on a free host that goes to sleep when nobody visits. The first visit after a quiet time can take several minutes while the backend starts. See [Hosting](#hosting).

---

## Screenshots

| | |
|---|---|
| ![Landing page](docs/screenshots/landing.png)<br>**Landing page.** The pitch, the rounds and how it works. | ![Resume review](docs/screenshots/resume.png)<br>**Resume review.** The AI reads your resume, you fix it, and claims are built from it. |
| ![Interview](docs/screenshots/interview.png)<br>**Interview.** One question at a time, with follow-ups when an answer is weak. | ![Report](docs/screenshots/report.png)<br>**Report.** It opens with the claims you couldn't defend. |

![Dashboard](docs/screenshots/dashboard.png)
**Dashboard.** Score trend, topic strength, readiness and retry improvement.

## Why this exists

- Students practise with generic question lists and get no feedback on their own resume.
- AI tools give one-off scores with no follow-up, little probing of your own projects, and no way to see improvement.
- Real interviewers spend most of the time on **your** resume and projects, but nobody practises defending them.

## What it does

1. **Sign up and onboard.** Profile, consent, then resume (PDF upload, scans included, or type the details by hand).
2. **Read and confirm.** An AI reads the resume. You check and fix what it found. Up to 8 *claims* are built from it, for example "Built a REST API with JWT".
3. **Choose a round.** HR, Technical, Project deep-dive or DSA discussion, at beginner, intermediate or advanced level.
4. **Interview with Mate.** A friendly interviewer asks questions one at a time from your own resume. It can speak the question (browser speech) and you can type or speak your answer.
5. **Get feedback after every answer.** Scores for correctness, depth and clarity, what went well, what to improve, and an example of a stronger answer. Weak answers get at most 2 follow-ups per topic.
6. **Retry once** and compare attempt 1 with attempt 2.
7. **Read your report.** It opens with **Claims you couldn't defend**, then a topic breakdown, strengths, weaknesses, retry improvements and next steps with working "Practise this" buttons.
8. **Track progress.** Dashboard (trend, topic strength, readiness, claims defended, retry improvement) and History with filters.
9. **Match a job description.** Paste a JD and see which required skills your resume covers (Strong match, Needs practice, Missing), then practise the gaps.

### The signature feature: claim checking

Each resume claim becomes one of four states, with your own words as evidence and a suggested better explanation:

| State shown | Meaning |
|---|---|
| Supported | You explained it well |
| Needs more detail | You were vague |
| Inconsistent | Your answers contradicted the claim |
| Untested | It never came up |

Claims never lower your score. Evidence must be quoted from the student's own answer.

---

## Architecture

```mermaid
flowchart LR
  U["Student browser<br/>React + Vite"] -->|"HTTPS, httpOnly cookie"| N["nginx<br/>serves the site, proxies /api"]
  N --> B["Spring Boot API<br/>auth, engine, resume, reports, jd"]
  B --> D[("PostgreSQL 16<br/>Flyway migrations")]
  B --> F[("Private resume storage<br/>random file names")]
  B --> OCR["Tesseract<br/>reads scanned PDFs"]
  B --> M["MeteredLlmProvider<br/>pacing, daily budget, call log"]
  M --> G["Hosted model: Groq<br/>openai/gpt-oss-120b, Zero Data Retention"]
  M -.->|"development"| O["Ollama<br/>llama3.2:3b on the laptop"]
```

On the live site, nginx and the backend run together in one container on Render, and the database is Neon Postgres. Locally, Docker Compose runs the database, backend and frontend as three containers.

**The AI never decides the flow.** A state machine in the backend does (CREATED, PLANNED, ASKING, AWAITING_ANSWER, EVALUATING, COMPLETED). The question plan is made by code: 8 beginner, 9 intermediate or 10 advanced topics, easy first, with a turn cap of 16. The AI only writes questions, reviews answers and reads resumes and job descriptions.

### Stack

| Part | Technology |
|---|---|
| Backend | Spring Boot 4.1.3, Java 21, Maven, JPA, Flyway, pdfbox, nimbus-jose-jwt, spring-security-crypto |
| Database | PostgreSQL 16 (Neon on the live site) |
| Frontend | React 18, Vite, TypeScript, Tailwind 3.4, react-router-dom 7, plain SVG charts |
| OCR | Tesseract (installed in the backend image) |
| Tests | JUnit and Testcontainers (real PostgreSQL), Vitest and Testing Library |
| Delivery | Docker Compose, a single-container build for hosting (`Dockerfile.hosted`), GitHub Actions |

---

## The AI layer

- **Provider interface.** `LlmProvider` has an Ollama implementation (local development) and a hosted one for any OpenAI-compatible service, chosen with `AI_PROVIDER`.
- **Output is never trusted.** Every AI reply is parsed and checked against a schema, repaired with up to 2 retries, and then replaced by a safe fallback. Invalid output is never shown to a user. An unknown `next_action` from the AI is replaced by a safe value chosen in code.
- **Metering.** Every call goes through `MeteredLlmProvider`. It limits parallel calls, paces calls per minute, stops new sessions when the 24-hour call count reaches `AI_DAILY_CALL_BUDGET`, and writes one row per call to `ai_calls` with **no content**.
- **Masking.** Email addresses, phone numbers and profile links are removed from resume text before it goes to a model.
- **Untrusted text stays data.** Resume text, answers and job descriptions are delimited in prompts, and everything is shown as plain text in the UI. Prompt-injection tests are part of the suite.
- **Versioned prompts and rubric.** Prompts are files in `backend/src/main/resources/prompts`, so they ship inside the jar:

  `question-v1`, `evaluate-v1`, `claims-v1`, `jd-v1`, `resume-structure-v1`

  Consistency reports record the prompt version and the rubric version (`rubric-v1`). A prompt or rubric change means a new version number and a new evaluation.
- **Reports are made by code.** Headlines, summaries, readiness and next steps come from real data with no extra AI call. A topic shows a number only after 2 scored answers.

---

## Evaluation

Honesty is a design rule here: no fake numbers, and the limits are stated next to the results.

### Scoring consistency

`ConsistencyEvalTest` sends 12 made-up answers (weak, average and strong, across HR, Technical and Project rounds, in `eval/samples.json`) to the real evaluator several times and writes a report to `eval/results/`. The answers are fictional, so the reports hold no student data.

| Model | Runs per answer | Average spread (SD) | Mean overall score: weak / average / strong | Order weak < average < strong |
|---|---|---|---|---|
| llama3.2:3b (local) | 5 | 0.1 | 3.2 / 6.2 / 7.8 | yes |
| openai/gpt-oss-120b (Groq, live site) | 5 | 0.3 | 2.5 / 7.1 / 8.8 | yes |

For the local model, no answer moved by 2 points or more between runs. On Groq, 1 of 12 answers did (a weak Project answer ranged from 2.0 to 4.0), and 1 of 60 runs returned no valid result and was counted as failed.

What this shows, and what it does not:

- Both models keep the order weak < average < strong, and are fairly steady between runs. Steady does not mean correct.
- **Both models blur "average" and "strong" in the HR round.** Locally the two score 7.4 and 7.7. On Groq the gap is about 1 point (7.3 and 8.3).
- The local model's claim checks are unreliable. The live site uses the hosted model, whose claim verdicts looked sensible on the sample answers.
- The made-up answers are few and written by the author. They test steadiness, not whether the scores match what a human interviewer would give.

---

## Privacy and security

What is stored: your account and profile, your resume file (private storage, random file name), the confirmed resume fields and claims, your answers, scores and feedback, and one metadata row per AI call. **Not stored:** extracted PDF text, job description text, audio, and any AI call content.

- **Deletion is a promise, and it is tested.** Delete your resume, all sessions or your whole account in Settings. Tests check that rows and files are really gone. Deleting sessions does not give back daily tries, which use their own counter.
- **Users cannot reach each other's data.** The user id always comes from the token. Other users' records return 404. Real-database tests (Testcontainers) cover reading, changing and deleting across users.
- **Auth.** Deny-by-default filter, JWT in an httpOnly cookie, login rate limiting, BCrypt cost 12, and changing your password logs out your other devices. If the login runs out while you work, the app sends you to the login page, and your typed answer draft stays on your device.
- **API hardening.** Security headers, an Origin check on state-changing requests, a 64 KB JSON body limit, errors in one shape with no personal content in logs, and 404 or 400 (not 500) for unknown paths and bad values.
- **Resume uploads.** PDF only, 5 MB, 6 pages, content checked (not just the file name). Scanned PDFs are read on the server with Tesseract, one at a time. The student always reviews what was read before confirming. On the live site the PDF file itself is kept on the container disk and disappears on restart, while the confirmed resume fields stay in the database.
- **AI provider.** The live site uses Groq with Zero Data Retention switched on. The consent text and `/privacy` page name the provider.
- **Voice.** The browser reads questions aloud and can type what you say. MockMate stores no audio. In Chrome the microphone audio may be processed by Google, and the consent text says so.
- **Secrets.** Only in `.env` or the host's settings, never committed. CI runs gitleaks secret scanning and Dependabot opens weekly update pull requests.

---

## Run it locally

Requirements: Docker, Java 21, Maven 3.9+, Node 22.

```bash
cp .env.example .env
# edit .env: set JWT_SECRET (a random string of 32+ characters) and POSTGRES_PASSWORD
docker compose up --build
```

- App: http://localhost:5173
- API: http://localhost:8080/api/v1/meta
- Health: http://localhost:8080/actuator/health

For faster iteration, run the pieces separately:

```bash
docker compose up db                        # database only
cd backend && mvn spring-boot:run           # API on :8080 (Flyway migrates on start)
cd frontend && npm install && npm run dev   # UI on :5173, proxies /api to :8080
```

### Choose the AI

- **Local (default):** install [Ollama](https://ollama.com), run `ollama pull llama3.2:3b`, keep `AI_PROVIDER=ollama`.
- **Hosted:** set `AI_PROVIDER=hosted`, `HOSTED_BASE_URL` (must start with `https://`), `HOSTED_MODEL` and `HOSTED_API_KEY`. For a free plan, set `AI_MAX_CALLS_PER_MINUTE` and `AI_DAILY_CALL_BUDGET` below your plan's limits so the app stops new sessions before the provider stops you.

### Read scanned PDFs

Set `MOCKMATE_RESUME_OCR_ENABLED=true`. This works only inside the Docker backend image, which installs Tesseract.

### Checks (same as CI)

```bash
cd backend && mvn verify
cd frontend && npm run lint && npm run typecheck && npm test && npm run build && npm audit --audit-level=high
```

### Evaluation tool

```powershell
# in backend/: scoring consistency on the made-up answers (calls the real AI)
mvn test "-Dtest=ConsistencyEvalTest" "-Deval=true" "-Druns=5" "-DpauseSeconds=8"
```

---

## Hosting

The live site runs on free plans, with no payment card:

- **App:** one container on Render (free web service), built from `Dockerfile.hosted`. nginx serves the website and proxies `/api` to the backend inside the same container. The host's `PORT` setting is used, and `/healthz` answers the host's health check.
- **Database:** Neon Postgres (free plan, direct connection with SSL).
- **AI:** Groq (free plan).
- **Settings:** the same names as in `.env.example`, entered in the host's settings page: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `ALLOWED_ORIGIN` (the exact live address), `COOKIE_SECURE=true`, the `HOSTED_*` and `AI_*` settings, and `MOCKMATE_RESUME_OCR_ENABLED=true`.
- **Memory:** the container was tested locally with a hard 512 MB limit and stayed at about 390 MiB while running.

A laptop mode also exists: `scripts/set-mode.ps1 live|local` switches `.env` between a local setup and a setup for a temporary public link with Tailscale Funnel. Funnel is not meant for production use.

---

## Project layout

```
backend/    Spring Boot API (com.mockmate: auth, common, meta, profile, account,
            resume, ai, engine, jd)
            src/main/resources/prompts/   versioned prompts
            src/main/resources/db/        Flyway migrations (new changes = new files)
frontend/   React app (components, pages, styles/tokens.css design tokens)
deploy/     nginx settings and start script for the single-container build
eval/       consistency samples and results
docs/       decisions log (docs/decisions.md), product and architecture documents
scripts/    set-mode.ps1 and data-check.sql
Dockerfile.hosted   one-container build used by the live site
```

The decisions log (`docs/decisions.md`) records every product and design choice with its reason.

---

## Honest limits

- **Hosting.** The live site runs on a small free instance (about 0.15 CPU and 512 MB). It sleeps after 15 minutes without visitors, and waking it takes several minutes while the backend starts. The free database also sleeps when idle, so the first request after a quiet time is slower.
- **Free AI plan.** About 100 calls a day in total, and one session uses 20 to 25 calls, so roughly 3 sessions a day across all users. The app refuses new sessions rather than failing halfway.
- **Scoring.** Both models tested give similar scores to average and strong HR answers. The AI's score is practice feedback, not a prediction of a real interview result, and it has not been compared with human interviewers' scores.
- **Local model.** llama3.2:3b is steady but its claim checks are unreliable. The live site uses the hosted model.
- **Audience.** Tested for IT students. Non-IT resumes are untested.
- **Retry.** The last question of a session cannot be retried.
- **Voice.** Speech recognition works only in Chrome and Edge. After a page reload Chrome may block speech until you click (the Replay button handles this).
- **Accounts.** No password reset and no email verification yet.
- **Scanned resumes.** Tesseract works best on clear scans. A blurry or tilted photo can come out wrong, so the app always shows the result for you to check, and typing the details by hand is always available. Reading a scan is slow on the free host.

## Possible next steps

A paid or always-on host, pace and filler-word metrics, interviewer personalities, password reset and email verification, "Download my data", and peer scoring.

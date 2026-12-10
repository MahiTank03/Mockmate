# MockMate

Resume-aware AI interview practice. Finds the claims on your resume you can't defend,
and helps you fix them before the real interview.

> Status: week 1 foundation (MM-001 to MM-006). See `docs/decisions.md`.

## Stack
Spring Boot 4.1 (Java 21) · React 18 + Vite + TypeScript + Tailwind · PostgreSQL 16 · Flyway · Docker

## Run locally

Requirements: Docker, Java 21, Maven 3.9+, Node 22.

```bash
cp .env.example .env            # then set JWT_SECRET and POSTGRES_PASSWORD
docker compose up --build       # db + backend + frontend
```

- App: http://localhost:5173
- API: http://localhost:8080/api/v1/meta
- Health: http://localhost:8080/actuator/health

Or run pieces separately for faster iteration:

```bash
docker compose up db                     # database only
cd backend && mvn spring-boot:run        # API on :8080 (Flyway migrates on start)
cd frontend && npm install && npm run dev  # UI on :5173, proxies /api to :8080
```

For local AI, run Ollama on your machine (bound to localhost) and `ollama pull llama3.1:8b`.

## Checks (same as CI)

```bash
cd backend && mvn verify
cd frontend && npm run lint && npm run typecheck && npm test && npm run build && npm audit --audit-level=high
```

CI also runs gitleaks secret scanning. Dependabot opens weekly update PRs.

## Layout
```
backend/   api, auth, ai, engine, resume, reports  (com.mockmate.*)
frontend/  src/components/ui, src/styles/tokens.css
prompts/   versioned prompts and rubric (from MM-044)
eval/      consistency + human-agreement scripts (MM-065, MM-113)
docs/      decisions log, PRD, architecture diagram
```

## Privacy
Never commit real resumes. Use fake resumes in development. See the Security document.

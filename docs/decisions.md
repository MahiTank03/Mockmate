# Decisions log

Resolves conflicts between the mockups and the v0.1 docs. Newest last.

## D1. Dark theme from the mockups replaces Frontend Spec section 4
The light theme (#f3f4f5 / navy) is dropped. Tokens live in `frontend/src/styles/tokens.css`.
Contrast rules from the spec still apply: `--muted` is for placeholders, icons and disabled
states only; body text uses `--text` or `--text-secondary`. Claim statuses always show icon + label.

## D2. Hidden for the MVP (in mockups, not in plan)
- Google / GitHub login buttons (OAuth is post-MVP)
- "Forgot password?" link (MM-016 is P2; shown only when it ships)
- "Pricing" link on the landing page
- "Download my data" in Settings (add ticket MM-109 if time allows; P2)

## D3. Readiness rule
Readiness uses all **completed** sessions (abandoned ones excluded), recency-weighted.
Under 3 completed sessions: show "Early data" and "Complete N more", where N = 3 − completed.
The card always states the count it is based on. (Mockup showing 6 sessions but
"based on 2" is a mock-data error.)

## D4. Daily session cap
Cap is per user per local calendar day. `sessions.local_date` is computed from
`users.timezone` (default Asia/Kolkata) at session creation. "Unlocks at 12:00 AM" means
the user's midnight. Abandoned sessions still count, to prevent cap abuse.

## D5. Copy
Landing stat "1 click to delete everything" becomes "Delete everything, anytime"
(account deletion requires a password).

## D6. Stack
Spring Boot 4.1 (Java 21), React 18 + Vite + TypeScript, Tailwind 3, PostgreSQL 16,
Flyway migrations. Spring Boot 3.x is past open-source support, so 4.x it is.

## D7. Schema additions vs Architecture doc
See comments marked ADDED in `V1__init.sql`: consent timestamps, research toggle,
experience level, timezone, onboarding step, job_descriptions, attempt_no, eval_status,
client_turn_id, better_explanation, ai_calls log.

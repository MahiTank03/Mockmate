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


## D8. Sign-up (MM-010)
- Endpoint: `POST /api/v1/auth/register` with `email`, `password`, `acceptTerms`. Returns 201.
- Email is trimmed and lower-cased before saving; uniqueness is case-insensitive.
- A taken email returns 409 "already exists, log in instead". This does reveal that an
  account exists; accepted for the MVP because it makes sign-up usable. Login rate limiting
  (MM-011) limits how much an attacker can learn from it.
- Passwords: BCrypt cost 12. 10 characters minimum, 72 bytes maximum (BCrypt ignores the rest),
  common passwords and the user's own email are rejected. No "must contain a symbol" rules.
- Errors carry a `field` so the form can show the message under the right input.
- Onboarding order is Profile, Consent, Resume (not Profile, Resume, Consent as in the mockup) because the Security document and Frontend Spec 6.3 say consent must come before any upload is sent.

- App shell: the notification bell from the mockups is hidden until notifications exist. On phones the sidebar opens as a drawer from a menu button, instead of the 4-item bottom bar in Frontend Spec 5.1, so Resume and JD matcher stay reachable.

- Resume upload: PDFs are checked (extension, content type, %PDF- signature, 5 MB, max 6 pages) and stored under a random name in private storage. The extracted text is not saved. Scanned or unreadable PDFs are rejected with 422 and nothing is stored. A new upload replaces the old resume. Onboarding gets a Skip for now button because manual entry is not built yet.

- AI layer: LlmProvider interface with an Ollama implementation for development. Model replies are parsed and checked by our own code, with up to 2 repair retries and then a safe fallback. JSON is read with Spring's JsonParserFactory to avoid Jackson 3 details. Prompts live in backend/src/main/resources/prompts so they ship inside the jar. Email addresses, phone numbers and profile links are removed from resume text before it goes to the model.
- Dev AI model is llama3.2:3b. OLLAMA_MODEL must match a model shown by 'ollama list', otherwise Ollama returns 404.
- Claims: max 8, replaced on each confirm. If the AI fails, claims are built from the confirmed skills and projects.
- Claim checks are forgiving: kind is not case-sensitive, an unknown kind becomes project or skill, and unusable items are skipped.
- Education is never sent for claim extraction; internships count as achievements.
- Claim quality: no real-looking example in the prompt; drop 'Learned', 'Knows' and 'Familiar with' claims from the AI; order project, achievement, skill.
- Known limit: llama3.2:3b can invent details or mis-tag claims. The student can delete claims. Recheck with a stronger model.
- Navigation: the app has a Home link to the landing page; the landing page shows a Dashboard button when logged in. The claims panel scrolls on its own on wide screens.
- Claim status merge: contradicted always stays; untested changes nothing; otherwise the latest of supported or vague wins.
- Practice: confirmed resume needed; every created session counts toward 3 per local day; turn cap 16.
- Question plan is made by code, not AI: 8 beginner, 9 intermediate, 10 advanced topics, easy first.
- Follow-ups and hints share the limit of 2 per topic.
- A follow-up is allowed only if every remaining topic can still be asked within 16 turns.
- Topic tags come from the question plan, not from the AI.
- Claim evidence must be the student's own words.
- If the AI cannot write a question, a fixed backup question is used.
- To fix in hardening: resume text marker cleaning can be bypassed with 5 angle brackets.
- The answer is saved before the AI reviews it.
- If review fails, the student can send again or skip.
- Project round judges all claims; other rounds judge only the topic's claim.
- A session with no reviewed answer ends as abandoned (it still counts in the daily cap).
- Edited evaluate-v1 before real use: the 0,0,0 example made the small model score 0.
- Interview screen shows feedback first, then the next question after Continue.
- Retry button stays hidden until retry is built (MM-057).
- An unknown next_action from the AI no longer rejects the review; the code picks a safe value.
- All app screens follow the mockups and the landing page style. Unbuilt features are marked coming soon or hidden.
- evaluate-v1 changed: fairer score guide, claims never lower scores, gives an example strong answer.

Interview screen: no claims box, one wide column, old questions fold into one line, reason limit 600 characters. Claims are still checked for the report.

Voice interviewer: robot Mate beside each question. Browser speech only (speaks questions, reacts to the score with fixed lines, mic types the answer, user presses Submit). No audio is stored by MockMate. Chrome may send mic audio to Google. A natural hosted voice can come later.

- 15 Dec: claim_status keeps its own claim text and survives claim deletion (claim_id nullable, ON DELETE SET NULL). Re-confirm keeps unchanged claims. Schema changes now go in new migration files (V2, V3...), never in V1. Delete resume in Settings must also decide what happens to these copies (later).

- 15 Dec: every new session saves all resume claims as untested in claim_status. Report headline and summary are made by code from real scores (no extra AI call). A topic needs 2 scored answers before the report shows a number. Report API: GET /api/v1/sessions/{id}/report (409 session_active while the session is running). Retry table and Practise this buttons stay hidden until retry is built.

- 15 Dec: report page is /session/:id/report inside the app shell. It shows real data only; retry table and Practise this buttons are hidden until retry is built. Finished-session card links to it.

- 16 Dec: History lists finished and abandoned sessions (not active), newest first, 10 per page, filters round and days (0, 7, 30, 90). Claims defended = supported out of claims really tested; shows a dash when none were tested. GET /api/v1/sessions/active lets Practice offer Resume for a running interview.

- 16 Dec: dashboard uses completed sessions only. Claims defended = newest result per claim text. Readiness: under 3 sessions Early data; from 3 it compares the latest 3 scores with the earlier ones (Improving / Steady / Slipping, 0.5 threshold). Retry improvement card is marked coming soon until retry exists.

- 16 Dec: RETRY. One retry per reviewed question, only while the session is active. A retry is a new turn (retry_of, seq = original + 100) with its own score and feedback. It never changes the plan, turn cap, claim results, topic scores or overall score (first attempts only). Retry turns are hidden from InterviewRepository.turns. If the AI fails the retry row is deleted. The last question of a session cannot be retried because the session ends right after it. API: POST /sessions/{id}/retry {turnId, answer, clientTurnId}, GET /sessions/{id}/retries.

- 17 Dec: report adds retries [{question, first, second, change}] and shows a Retry improvements table (empty state explains how to retry). Dashboard adds retryImprovement (average second minus first over retried questions in completed sessions) and retriedQuestions. Retry numbers are shown separately; overall score and topic scores stay first-attempt only.

- 17 Dec: Deleting a resume also deletes the claim_status rows (and their copied claim text) of all that user's sessions. Old reports keep scores, feedback and answers but lose claim results. Settings slice: profile edit, change password, privacy card, danger zone with delete resume / delete all sessions / delete account (password required), plus cascade tests.

- 17 Dec: Deleting a resume also deletes the claim_status rows (and their copied claim text) of all that user's sessions. Old reports keep scores, feedback and answers but lose claim results. Settings slice: profile edit, change password, privacy card, danger zone with delete resume / delete all sessions / delete account (password required), plus cascade tests.
- 17 Dec: API: DELETE /resumes/{id}, DELETE /sessions, DELETE /sessions/{id}, DELETE /me with the password in the body, PUT /me/password, PUT /me/research. Wrong current password counts toward the login lockout. Known gaps for hardening: deleting sessions resets the daily cap of 3, and changing the password does not end other logins.
- 2026-12-17: Next slice is privacy polish: delete buttons first, then /privacy page and consent text.
- 2026-12-17: One session can be deleted from its report or History, after a confirm box. Deleting from the report goes to History.
- 2026-12-17: Public /privacy page added. Data is kept until the user deletes it.
- 2026-12-17: Daily limit uses its own counter, so deleting sessions does not give tries back. Deleting the account removes the counter.
- 2026-12-17: Changing the password logs out all other devices. The current device stays logged in.
- 2026-12-17: Unknown API paths return 404 and badly typed values return 400, not 500.
- 2026-12-17: Cross-user tests run against a real temporary PostgreSQL (Testcontainers).
- 2026-12-18: API gets security headers, an Origin check on changing requests (allowed list from env MOCKMATE_SECURITY_ALLOWED_ORIGINS, set it at deploy), and a 64 KB JSON body cap.
- 2026-12-18: All AI calls go through MeteredLlmProvider. It logs metadata only to ai_calls, runs at most 2 calls at once and queues at most 10.
- 2026-12-18: Hosted AI uses any OpenAI-compatible service chosen by env (AI_PROVIDER=hosted, HOSTED_BASE_URL, HOSTED_MODEL, HOSTED_API_KEY). https only, key only in .env, one retry on temporary errors.
- 2026-12-18: Consistency script (MM-065) is the test ConsistencyEvalTest. It runs only with -Deval=true, uses the real AnswerEvaluator and prompt on 12 made-up answers in eval/samples.json, and writes eval/results/consistency-*.md and .csv. Samples are fictional, so results can be committed.
- 2026-12-18: Live site serves frontend and /api from one address (cookies need it). Hosted AI is Groq with Zero Data Retention on. Privacy text names Groq and the US.
- 2026-12-18: Free Groq limits are 10 calls/min and 100/day. App paces AI calls (AI_MAX_CALLS_PER_MINUTE=8) and stops new sessions at AI_DAILY_CALL_BUDGET=85 calls in 24 hours.
- 2026-12-19: JD matcher. One AI call per job description (prompt jd-v1) only reads the required skills; matching is plain code. Strong match = on resume and a related claim was supported in a past session; Needs practice = on resume but never explained, vague or contradicted; Missing = not on resume. Job description text is not saved. Limits: 5 matches per hour per user, and it respects AI_DAILY_CALL_BUDGET. API: POST /api/v1/jd/match.
- 2026-12-19: JD screen at /jd (menu item JD matcher). Practice page links to it. The Practise-these-skills button stays disabled until targeted practice is built.
- 2026-12-19: Targeted practice. A session can have a focus of up to 5 skills or claims (sessions.focus, migration V5). Focus topics are asked first. JD button starts a Technical round; report Explain steps start a Project round on that claim; Revisit steps start the round that matches the topic.
- 2026-12-19: Practise buttons (MM-133) use a shared PracticeButton. It reads your profile difficulty from /sessions/today, creates the session with the focus, and opens it. JD gap order: needs practice first, then missing, at most 5. Dashboard steps now carry round and focus like report steps.
- 2026-12-19: Manual resume entry. POST /api/v1/resumes/manual makes an empty resume with no file (source manual). It needs AI consent like an upload and replaces the older resume. The student fills the existing review form and confirms. The button shows only when there is no resume yet.
- 2026-12-19: Skill suggestions in the resume form come from a built-in list (src/lib/skillSuggestions.ts); any other skill can still be typed. The manual entry button shows only when there is no resume yet. Onboarding keeps Skip for now and says to type details on the Resume page.
- 2026-12-19: Study export (MM-108). StudyExportTest (run with -Dexport=true) exports first-attempt scored answers of students who switched on research use, at most 3 per student and 60 in total, with names, emails, phones, links, college and the researcher's extra terms hidden. Raters get a sheet without AI scores; the AI scores stay in key-PRIVATE.csv. Files go to eval/export, which git ignores. The researcher must skim the sheet before sharing.
- 2026-12-20: Agreement report (MM-113). AgreementRunTest reads eval/export/key-PRIVATE.csv and rater-<name>.csv files, writes eval/results/agreement-*.md and an items csv with only item ids and numbers. Raters appear as Rater A, B, C. -Dagreement=demo makes a clearly marked synthetic report that git ignores.
- After-login screens reuse the landing page animation parts (Reveal, SpotlightCard, Glow, fade-up). All motion is behind motion-safe. Number count-up is postponed until the Dashboard tests are checked.
- MM-135: after-login screens share the landing page look (grid background, glowing menu, spotlight cards, staggered entrance). Each page fades in once through one steady wrapper so it does not replay when data arrives. Loading boxes keep the layout stable. Cards use a slide-only animation so nothing goes blank.
- MM-139: Groq consistency re-run with 5 runs per answer (eval/results/consistency-20261220-1812.md). Order weak < average < strong holds; 1 of 60 runs failed; one weak project answer moved by 2 points. README table updated with these numbers.
- MM-140: scanned PDF resumes are read with Tesseract inside the backend image (no AI calls, nothing leaves the server). Off unless MOCKMATE_RESUME_OCR_ENABLED=true. One scan at a time, 40 seconds per page, pages over 5000 pixels are skipped, temporary images are deleted. Manual entry stays as the fallback.
- MM-141: one-container hosted build (Dockerfile.hosted: nginx + backend, port from PORT). Resume PDFs stay on the container disk, because they are read once right after upload and a lost file falls back to typing details by hand. Tested locally with a 512 MB limit (docker-compose.hosted-test.yml).
- MM-143: live site on Render free (one container from Dockerfile.hosted) with Neon Postgres; README rewritten with the live link, hosting notes, scanned-PDF reading and the 5-run Groq numbers. No study is mentioned.
- MM-144: tab icon (public/favicon.svg, the landing page logo), new outline button style for 'Upload a different PDF' and 'Cancel' on the Resume page, and target role suggestions (browser datalist, free typing still allowed) in onboarding and Settings.
- MM-145: phone layout. The interview top bar fits small screens (logo hidden, shorter progress bar, buttons do not wrap), the page can no longer be wider than the screen, and the History table uses less padding on phones.
- MM-146: an answer scoring 7 or more moves on to the next main question. Follow-ups (max 2 per question, set by NextStep) are only asked after weaker answers. The interview counter shows follow-up when the current card is one.
- MM-147: repo polish. README badges and screenshots section (docs/screenshots). No license and no authors line, on purpose. Both remotes get the same files with the normal push.
- MM-148: contributors. Removed the Co-Authored-By lines from the history of main, so only the owner shows as contributor. No co-author lines in new commits.
- MM-149: her repo shows Mahi Tank as author. A script outside the repo (C:\Projects\push-her.ps1) rewrites the author on a temporary branch and pushes it to her repo. Own repo keeps Nikunj as author. Never use git push her main again.
- MM-150: landing top bar on phones. Buttons stay on one line, tighter spacing, button says Start on small screens and Start practising from the sm size up.

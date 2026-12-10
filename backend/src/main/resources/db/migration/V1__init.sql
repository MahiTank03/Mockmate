-- MockMate schema v1 (MM-005)
-- Differences from the Architecture doc are marked "ADDED" with the screen that needs them.

CREATE TABLE users (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email                 TEXT NOT NULL,
    password_hash         TEXT NOT NULL,
    role                  TEXT NOT NULL DEFAULT 'student'
                          CHECK (role IN ('student', 'rater', 'admin')),   -- ADDED: access model
    display_name          TEXT,                                            -- ADDED: "Aarav Rao" in top bar
    target_role           TEXT,
    experience_level      TEXT CHECK (experience_level IN ('student', 'fresher', 'experienced')), -- ADDED: onboarding step 1
    difficulty            TEXT NOT NULL DEFAULT 'intermediate'
                          CHECK (difficulty IN ('beginner', 'intermediate', 'advanced')),
    timezone              TEXT NOT NULL DEFAULT 'Asia/Kolkata',            -- ADDED: daily cap resets at local midnight
    onboarding_step       SMALLINT NOT NULL DEFAULT 1,                     -- ADDED: "Save and exit" resumes here
    age_confirmed_at      TIMESTAMPTZ,                                     -- ADDED: signup checkbox
    privacy_accepted_at   TIMESTAMPTZ,                                     -- ADDED: signup checkbox
    privacy_version       TEXT,
    ai_consent_at         TIMESTAMPTZ,                                     -- ADDED: onboarding step 3, required before upload
    research_consent      BOOLEAN NOT NULL DEFAULT false,                  -- ADDED: Settings toggle
    research_consent_at   TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX users_email_lower_idx ON users (lower(email));

CREATE TABLE resumes (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id               UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    file_ref              TEXT,                       -- random server-side name; NULL for manual entry
    source                TEXT NOT NULL DEFAULT 'upload' CHECK (source IN ('upload', 'manual')),
    parse_status          TEXT NOT NULL DEFAULT 'pending'
                          CHECK (parse_status IN ('pending', 'parsed', 'failed', 'scanned')),
    parsed                JSONB,                      -- education, skills, projects, experience
    low_confidence_fields TEXT[] NOT NULL DEFAULT '{}', -- ADDED: "Please check" badges
    confirmed             BOOLEAN NOT NULL DEFAULT false,
    confirmed_at          TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX resumes_user_idx ON resumes (user_id, created_at DESC);

CREATE TABLE claims (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resume_id             UUID NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    text                  TEXT NOT NULL,
    kind                  TEXT NOT NULL CHECK (kind IN ('skill', 'project', 'achievement')),
    project_name          TEXT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX claims_resume_idx ON claims (resume_id);

-- ADDED: in the PRD data model but missing from the Architecture schema
CREATE TABLE job_descriptions (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id               UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    text                  TEXT NOT NULL CHECK (char_length(text) <= 10000),
    extracted_skills      JSONB,
    match_result          JSONB,                      -- skill, status, why
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX jd_user_idx ON job_descriptions (user_id, created_at DESC);

CREATE TABLE sessions (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id               UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    resume_id             UUID REFERENCES resumes(id) ON DELETE SET NULL,
    job_description_id    UUID REFERENCES job_descriptions(id) ON DELETE SET NULL,
    round_type            TEXT NOT NULL CHECK (round_type IN ('hr', 'technical', 'project', 'dsa')),
    difficulty            TEXT NOT NULL CHECK (difficulty IN ('beginner', 'intermediate', 'advanced')),
    status                TEXT NOT NULL DEFAULT 'active'
                          CHECK (status IN ('active', 'completed', 'abandoned')),
    state                 TEXT NOT NULL DEFAULT 'CREATED', -- engine state machine
    plan                  JSONB,
    turn_cap              SMALLINT NOT NULL,
    local_date            DATE NOT NULL,              -- ADDED: day in user's timezone, for the daily cap
    overall_score         NUMERIC(3,1),               -- ADDED: History and dashboard
    summary               JSONB,                      -- ADDED: report headline and aggregates
    model                 TEXT,
    prompt_version        TEXT,
    rubric_version        TEXT,
    started_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    ended_at              TIMESTAMPTZ
);
CREATE INDEX sessions_user_idx ON sessions (user_id, started_at DESC);
CREATE INDEX sessions_cap_idx  ON sessions (user_id, local_date);

CREATE TABLE turns (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id            UUID NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
    seq                   INT NOT NULL,
    plan_index            SMALLINT,                   -- ADDED: which planned topic this belongs to
    question              TEXT NOT NULL,
    answer                TEXT CHECK (char_length(answer) <= 2000),
    client_turn_id        UUID,                       -- ADDED: idempotent submit
    is_followup           BOOLEAN NOT NULL DEFAULT false,
    retry_of              UUID REFERENCES turns(id) ON DELETE CASCADE,
    attempt_no            SMALLINT NOT NULL DEFAULT 1, -- ADDED: in PRD, missing in Architecture
    eval_status           TEXT NOT NULL DEFAULT 'pending'
                          CHECK (eval_status IN ('pending', 'scored', 'failed', 'skipped')), -- ADDED: "We couldn't review that answer"
    scores                JSONB,                      -- correctness, depth, clarity
    reason                TEXT,
    feedback              JSONB,                      -- went_well, improve, better_answer_outline
    topic_tags            TEXT[] NOT NULL DEFAULT '{}',
    next_action           TEXT CHECK (next_action IN ('follow_up', 'next_topic', 'hint')),
    ai_raw                JSONB,                      -- validated output only
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (session_id, seq),
    UNIQUE (session_id, client_turn_id)
);

CREATE TABLE claim_status (
    session_id            UUID NOT NULL REFERENCES sessions(id) ON DELETE CASCADE,
    claim_id              UUID NOT NULL REFERENCES claims(id) ON DELETE CASCADE,
    status                TEXT NOT NULL DEFAULT 'untested'
                          CHECK (status IN ('untested', 'supported', 'vague', 'contradicted')),
    evidence              TEXT,
    better_explanation    TEXT,                       -- ADDED: "Say it like this"
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (session_id, claim_id)
);

CREATE TABLE human_ratings (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    turn_id               UUID NOT NULL REFERENCES turns(id) ON DELETE CASCADE,
    rater_id              UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    scores                JSONB NOT NULL,
    notes                 TEXT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (turn_id, rater_id)
);

-- ADDED: AI call log (MM-045). Never stores prompt or answer content.
CREATE TABLE ai_calls (
    id                    BIGSERIAL PRIMARY KEY,
    session_id            UUID REFERENCES sessions(id) ON DELETE SET NULL,
    purpose               TEXT NOT NULL,              -- parse, claims, evaluate, report, jd
    provider              TEXT NOT NULL,
    model                 TEXT NOT NULL,
    prompt_version        TEXT NOT NULL,
    latency_ms            INT,
    in_tokens             INT,
    out_tokens            INT,
    validation_result     TEXT NOT NULL CHECK (validation_result IN ('ok', 'repaired', 'fallback', 'error')),
    retry_count           SMALLINT NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ai_calls_created_idx ON ai_calls (created_at);

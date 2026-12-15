CREATE TABLE users (
    id            UUID PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(200) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN'))
);

CREATE TABLE refresh_tokens (
    id         UUID PRIMARY KEY,
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64)  NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    revoked    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash)
);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens (user_id);

CREATE TABLE skills (
    id              UUID PRIMARY KEY,
    normalized_name VARCHAR(120) NOT NULL,
    display_name    VARCHAR(120) NOT NULL,
    category        VARCHAR(30)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_skills_normalized UNIQUE (normalized_name)
);

CREATE TABLE candidate_profiles (
    id                   UUID PRIMARY KEY,
    user_id              UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    phone                VARCHAR(40),
    headline             VARCHAR(200),
    summary              TEXT,
    current_title        VARCHAR(200),
    years_of_experience  DOUBLE PRECISION,
    location             VARCHAR(200),
    profile_version      BIGINT       NOT NULL DEFAULT 1,
    created_at           TIMESTAMPTZ  NOT NULL,
    updated_at           TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_candidate_user UNIQUE (user_id)
);

CREATE TABLE resumes (
    id                UUID PRIMARY KEY,
    candidate_id      UUID         NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    original_filename VARCHAR(255) NOT NULL,
    stored_path       VARCHAR(500) NOT NULL,
    content_type      VARCHAR(120) NOT NULL,
    size_bytes        BIGINT       NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    error_message     VARCHAR(500),
    attempt_count     INTEGER      NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_resume_status CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED', 'REPLACED'))
);
CREATE INDEX idx_resumes_candidate ON resumes (candidate_id, created_at DESC);

CREATE TABLE candidate_skills (
    id           UUID PRIMARY KEY,
    candidate_id UUID        NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    skill_id     UUID        NOT NULL REFERENCES skills (id),
    source       VARCHAR(20) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_candidate_skill UNIQUE (candidate_id, skill_id)
);
CREATE INDEX idx_candidate_skills_candidate ON candidate_skills (candidate_id);

CREATE TABLE candidate_experiences (
    id           UUID PRIMARY KEY,
    candidate_id UUID         NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    title        VARCHAR(200) NOT NULL,
    company      VARCHAR(200),
    start_date   DATE,
    end_date     DATE,
    is_current   BOOLEAN      NOT NULL DEFAULT FALSE,
    description  TEXT,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_candidate_experiences_candidate ON candidate_experiences (candidate_id);

CREATE TABLE candidate_educations (
    id           UUID PRIMARY KEY,
    candidate_id UUID         NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    institution  VARCHAR(200),
    degree       VARCHAR(200),
    field        VARCHAR(200),
    start_year   INTEGER,
    end_year     INTEGER,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL
);

CREATE TABLE candidate_certifications (
    id           UUID PRIMARY KEY,
    candidate_id UUID         NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    name         VARCHAR(200) NOT NULL,
    issuer       VARCHAR(200),
    year_awarded INTEGER,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL
);

CREATE TABLE candidate_projects (
    id           UUID PRIMARY KEY,
    candidate_id UUID         NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    name         VARCHAR(200) NOT NULL,
    description  TEXT,
    technologies VARCHAR(500),
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL
);

CREATE TABLE job_preferences (
    id                UUID PRIMARY KEY,
    candidate_id      UUID        NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    experience_level  VARCHAR(20),
    employment_types  VARCHAR(200),
    work_modes        VARCHAR(100),
    salary_min        INTEGER,
    salary_max        INTEGER,
    currency          VARCHAR(3),
    preference_version BIGINT     NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL,
    updated_at        TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_preference_candidate UNIQUE (candidate_id),
    CONSTRAINT ck_salary_range CHECK (salary_min IS NULL OR salary_max IS NULL OR salary_min <= salary_max)
);

CREATE TABLE preferred_locations (
    id            UUID PRIMARY KEY,
    preference_id UUID         NOT NULL REFERENCES job_preferences (id) ON DELETE CASCADE,
    city          VARCHAR(120),
    region        VARCHAR(120),
    country       VARCHAR(120),
    remote_ok     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_preferred_locations_pref ON preferred_locations (preference_id);

CREATE TABLE preferred_job_titles (
    id               UUID PRIMARY KEY,
    preference_id    UUID         NOT NULL REFERENCES job_preferences (id) ON DELETE CASCADE,
    title            VARCHAR(200) NOT NULL,
    normalized_title VARCHAR(200) NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_preferred_titles_pref ON preferred_job_titles (preference_id);

CREATE TABLE excluded_companies (
    id              UUID PRIMARY KEY,
    preference_id   UUID         NOT NULL REFERENCES job_preferences (id) ON DELETE CASCADE,
    company_name    VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL
);

CREATE TABLE companies (
    id              UUID PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_companies_normalized UNIQUE (normalized_name)
);

CREATE TABLE job_sources (
    code            VARCHAR(40) PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,
    enabled         BOOLEAN      NOT NULL,
    last_status     VARCHAR(30)  NOT NULL,
    last_error      VARCHAR(500),
    last_success_at TIMESTAMPTZ,
    updated_at      TIMESTAMPTZ  NOT NULL
);

INSERT INTO job_sources (code, name, enabled, last_status, updated_at) VALUES
    ('SAMPLE', 'Labeled sample dataset', TRUE, 'NEVER_RUN', NOW()),
    ('GREENHOUSE', 'Greenhouse public job board API', FALSE, 'DISABLED', NOW()),
    ('LEVER', 'Lever public postings API', FALSE, 'DISABLED', NOW()),
    ('ADZUNA', 'Adzuna API (credentials required)', FALSE, 'DISABLED', NOW());

CREATE TABLE jobs (
    id                   UUID PRIMARY KEY,
    source_code          VARCHAR(40)  NOT NULL REFERENCES job_sources (code),
    external_id          VARCHAR(200) NOT NULL,
    company_id           UUID         REFERENCES companies (id),
    title                VARCHAR(300) NOT NULL,
    normalized_title     VARCHAR(300) NOT NULL,
    description          TEXT,
    location             VARCHAR(300),
    normalized_location  VARCHAR(300),
    employment_type      VARCHAR(40),
    experience_level     VARCHAR(40),
    min_years            DOUBLE PRECISION,
    max_years            DOUBLE PRECISION,
    salary_min           INTEGER,
    salary_max           INTEGER,
    salary_currency      VARCHAR(3),
    remote_status        VARCHAR(20)  NOT NULL,
    posted_at            TIMESTAMPTZ,
    expires_at           TIMESTAMPTZ,
    application_url      VARCHAR(1000),
    normalized_url       VARCHAR(1000),
    content_hash         VARCHAR(64)  NOT NULL,
    status               VARCHAR(20)  NOT NULL,
    first_seen_at        TIMESTAMPTZ  NOT NULL,
    last_seen_at         TIMESTAMPTZ  NOT NULL,
    created_at           TIMESTAMPTZ  NOT NULL,
    updated_at           TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_job_source_external UNIQUE (source_code, external_id),
    CONSTRAINT ck_job_status CHECK (status IN ('ACTIVE', 'EXPIRED'))
);
CREATE INDEX idx_jobs_status_posted ON jobs (status, posted_at DESC);
CREATE INDEX idx_jobs_normalized_url ON jobs (normalized_url);
CREATE INDEX idx_jobs_content_hash ON jobs (content_hash);
CREATE INDEX idx_jobs_title_location ON jobs (normalized_title, normalized_location);

CREATE TABLE job_skills (
    id         UUID PRIMARY KEY,
    job_id     UUID        NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    skill_id   UUID        NOT NULL REFERENCES skills (id),
    required   BOOLEAN     NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_job_skill UNIQUE (job_id, skill_id)
);
CREATE INDEX idx_job_skills_job ON job_skills (job_id);

CREATE TABLE job_ingestion_runs (
    id              UUID PRIMARY KEY,
    source_code     VARCHAR(40)  NOT NULL REFERENCES job_sources (code),
    status          VARCHAR(20)  NOT NULL,
    started_at      TIMESTAMPTZ  NOT NULL,
    finished_at     TIMESTAMPTZ,
    fetched_count   INTEGER      NOT NULL DEFAULT 0,
    inserted_count  INTEGER      NOT NULL DEFAULT 0,
    updated_count   INTEGER      NOT NULL DEFAULT 0,
    duplicate_count INTEGER      NOT NULL DEFAULT 0,
    error_message   VARCHAR(500),
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_ingestion_runs_source ON job_ingestion_runs (source_code, started_at DESC);

CREATE TABLE catalog_state (
    id         SMALLINT PRIMARY KEY,
    version    BIGINT      NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_catalog_singleton CHECK (id = 1)
);
INSERT INTO catalog_state (id, version, updated_at) VALUES (1, 1, NOW());

CREATE TABLE recommendations (
    id                 UUID PRIMARY KEY,
    candidate_id       UUID           NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    job_id             UUID           NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    score              DOUBLE PRECISION NOT NULL,
    required_coverage  DOUBLE PRECISION NOT NULL,
    breakdown_json     TEXT           NOT NULL,
    explanation        TEXT           NOT NULL,
    profile_version    BIGINT         NOT NULL,
    preference_version BIGINT         NOT NULL,
    catalog_version    BIGINT         NOT NULL,
    generated_at       TIMESTAMPTZ    NOT NULL,
    created_at         TIMESTAMPTZ    NOT NULL,
    updated_at         TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_recommendation UNIQUE (candidate_id, job_id)
);
CREATE INDEX idx_recommendations_candidate_score ON recommendations (candidate_id, score DESC);

CREATE TABLE recommendation_feedback (
    id                UUID PRIMARY KEY,
    candidate_id      UUID        NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    job_id            UUID        NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    recommendation_id UUID        REFERENCES recommendations (id) ON DELETE SET NULL,
    feedback_type     VARCHAR(30) NOT NULL,
    comment           VARCHAR(1000),
    created_at        TIMESTAMPTZ NOT NULL,
    updated_at        TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_feedback_type CHECK (feedback_type IN ('RELEVANT', 'NOT_RELEVANT', 'DISMISS'))
);
CREATE INDEX idx_feedback_candidate ON recommendation_feedback (candidate_id);

CREATE TABLE saved_jobs (
    id           UUID PRIMARY KEY,
    candidate_id UUID        NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    job_id       UUID        NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_saved_job UNIQUE (candidate_id, job_id)
);

CREATE TABLE job_applications (
    id           UUID PRIMARY KEY,
    candidate_id UUID         NOT NULL REFERENCES candidate_profiles (id) ON DELETE CASCADE,
    job_id       UUID         NOT NULL REFERENCES jobs (id) ON DELETE CASCADE,
    status       VARCHAR(20)  NOT NULL,
    notes        VARCHAR(2000),
    applied_at   TIMESTAMPTZ  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_application UNIQUE (candidate_id, job_id),
    CONSTRAINT ck_application_status CHECK (status IN ('APPLIED', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN'))
);
CREATE INDEX idx_applications_candidate ON job_applications (candidate_id, applied_at DESC);

CREATE TABLE jobs (
    id                    UUID PRIMARY KEY,
    source_code           VARCHAR(40) NOT NULL,
    external_id           VARCHAR(200) NOT NULL,
    title                 VARCHAR(300) NOT NULL,
    company               VARCHAR(200),
    description           TEXT,
    location              VARCHAR(300),
    employment_type       VARCHAR(40),
    experience_level      VARCHAR(40),
    min_years             DOUBLE PRECISION,
    max_years             DOUBLE PRECISION,
    salary_min            INTEGER,
    salary_max            INTEGER,
    salary_currency       VARCHAR(3),
    remote_status         VARCHAR(20) NOT NULL,
    posted_at             TIMESTAMPTZ,
    expires_at            TIMESTAMPTZ,
    application_url       VARCHAR(1000),
    normalized_url        VARCHAR(1000),
    content_hash          VARCHAR(64) NOT NULL,
    required_skills_json  TEXT,
    preferred_skills_json TEXT,
    status                VARCHAR(20) NOT NULL,
    created_at            TIMESTAMPTZ NOT NULL,
    updated_at            TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_job_source_external UNIQUE (source_code, external_id),
    CONSTRAINT ck_job_status CHECK (status IN ('ACTIVE', 'EXPIRED'))
);

CREATE INDEX idx_jobs_active_posted ON jobs (status, posted_at DESC);
CREATE INDEX idx_jobs_normalized_url ON jobs (normalized_url);
CREATE INDEX idx_jobs_title_location ON jobs (title, location);

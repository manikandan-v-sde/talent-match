CREATE TABLE preferred_skills (
    id              UUID PRIMARY KEY,
    preference_id   UUID         NOT NULL REFERENCES job_preferences (id) ON DELETE CASCADE,
    skill_name      VARCHAR(120) NOT NULL,
    normalized_name VARCHAR(120) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_preferred_skills_pref ON preferred_skills (preference_id);

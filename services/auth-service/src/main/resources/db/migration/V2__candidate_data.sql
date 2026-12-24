CREATE TABLE candidate_data (
    user_id          UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    profile_json     TEXT NOT NULL,
    preferences_json TEXT NOT NULL,
    profile_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at       TIMESTAMPTZ NOT NULL
);

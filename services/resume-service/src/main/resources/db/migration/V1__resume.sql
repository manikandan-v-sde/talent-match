CREATE TABLE resumes (
    id                UUID PRIMARY KEY,
    user_id           UUID NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    content_type      VARCHAR(120) NOT NULL,
    size_bytes        BIGINT NOT NULL,
    status            VARCHAR(20) NOT NULL,
    parsed_json       TEXT,
    error_message     VARCHAR(500),
    created_at        TIMESTAMPTZ NOT NULL,
    updated_at        TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_resume_status CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
);

CREATE INDEX idx_resumes_user_created ON resumes (user_id, created_at DESC);

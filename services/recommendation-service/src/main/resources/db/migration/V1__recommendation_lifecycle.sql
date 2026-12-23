CREATE TABLE recommendations (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    job_id UUID NOT NULL,
    score DOUBLE PRECISION NOT NULL,
    response_json TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_recommendation_user_job UNIQUE (user_id, job_id)
);
CREATE INDEX idx_recommendations_user_score ON recommendations (user_id, score DESC);

CREATE TABLE recommendation_feedback (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    job_id UUID NOT NULL,
    job_title VARCHAR(500) NOT NULL,
    feedback_type VARCHAR(30) NOT NULL,
    comment VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_feedback_type CHECK (feedback_type IN ('RELEVANT', 'NOT_RELEVANT', 'DISMISS'))
);
CREATE INDEX idx_feedback_user ON recommendation_feedback (user_id);

CREATE TABLE saved_jobs (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    job_id UUID NOT NULL,
    job_json TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_saved_job_user_job UNIQUE (user_id, job_id)
);
CREATE INDEX idx_saved_jobs_user_created ON saved_jobs (user_id, created_at DESC);

CREATE TABLE job_applications (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    job_id UUID NOT NULL,
    job_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    notes VARCHAR(2000),
    applied_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_application_user_job UNIQUE (user_id, job_id),
    CONSTRAINT ck_application_status CHECK (status IN ('APPLIED', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN'))
);
CREATE INDEX idx_applications_user_applied ON job_applications (user_id, applied_at DESC);

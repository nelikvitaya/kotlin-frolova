CREATE TABLE cleaning_history (
    event_id UUID PRIMARY KEY,
    task_id BIGINT NOT NULL UNIQUE,
    zone_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    estimated_minutes INTEGER NOT NULL CHECK (estimated_minutes BETWEEN 1 AND 240),
    completed_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX cleaning_history_completed_idx ON cleaning_history(completed_at DESC, task_id DESC);

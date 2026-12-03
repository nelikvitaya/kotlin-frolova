CREATE TABLE outbox (
    event_id UUID PRIMARY KEY,
    task_id BIGINT NOT NULL UNIQUE REFERENCES cleaning_tasks(id),
    payload TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    available_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(500)
);
CREATE INDEX outbox_pending_idx ON outbox(available_at, created_at) WHERE sent_at IS NULL;

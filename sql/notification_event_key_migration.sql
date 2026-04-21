-- Standalone copy of the Flyway migration for teams not using Flyway versioned files.
-- PostgreSQL: one notification per business event per recipient via event_key uniqueness.

CREATE TABLE IF NOT EXISTS notification (
    id              BIGSERIAL PRIMARY KEY,
    event_key       VARCHAR(255) NOT NULL,
    recipient_id    BIGINT       NOT NULL,
    title           VARCHAR(512) NOT NULL,
    message         TEXT         NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    reference_type  VARCHAR(64),
    reference_id    BIGINT,
    is_read         BOOLEAN      NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_notification_event_key ON notification (event_key);

CREATE INDEX IF NOT EXISTS idx_notification_recipient_read_created
    ON notification (recipient_id, is_read, created_at DESC);

-- Example idempotent insert (same as JdbcTemplate in NotificationIdempotentInsertRepository):
-- INSERT INTO notification (event_key, recipient_id, title, message, created_at, reference_type, reference_id, is_read)
-- VALUES ($1, $2, $3, $4, $5, $6, $7, FALSE)
-- ON CONFLICT (event_key) DO NOTHING
-- RETURNING id;

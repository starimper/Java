-- SIS 3: transactional outbox. EnrollmentService's transaction writes the event here, in the SAME transaction as the
-- enrollment, so "enrolled" and "event recorded" commit or roll back together. A relay reads the unpublished rows and
-- sends them to Kafka later (so a dead broker or a crash between commit and send no longer loses the event).
CREATE TABLE outbox_event (
    id           BIGSERIAL    PRIMARY KEY,          -- relay order = insert order
    event_id     UUID         NOT NULL UNIQUE,      -- the StudentEnrolled.eventId, also what consumers deduplicate on
    topic        VARCHAR(200) NOT NULL,
    msg_key      VARCHAR(100) NOT NULL,             -- Kafka key (enrollment id)
    payload      JSONB        NOT NULL,             -- the event as JSON
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ                        -- NULL = still waiting for Kafka
);

-- The relay only looks at unpublished rows: a small partial index stays small however many rows are published.
CREATE INDEX idx_outbox_unpublished ON outbox_event (id) WHERE published_at IS NULL;

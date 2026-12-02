-- SIS 3: tables used by the Kafka consumer (feature "notification").

-- Idempotency: one row per event that has been handled. The consumer inserts the event id in the SAME
-- transaction as its own work, so "handled" and "work done" commit or roll back together.
CREATE TABLE processed_event (
    event_id   UUID        PRIMARY KEY,
    handled_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- What the consumer does with a StudentEnrolled event: it records a notification for the student.
CREATE TABLE notification (
    id         BIGSERIAL    PRIMARY KEY,
    student_id BIGINT       NOT NULL,
    course_id  BIGINT       NOT NULL REFERENCES course (id),
    message    VARCHAR(300) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_notification_student ON notification (student_id, id);

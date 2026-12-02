CREATE TABLE processed_event (
    event_id   UUID        PRIMARY KEY,
    handled_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE notification (
    id         BIGSERIAL    PRIMARY KEY,
    student_id BIGINT       NOT NULL,
    course_id  BIGINT       NOT NULL REFERENCES course (id),
    message    VARCHAR(300) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_notification_student ON notification (student_id, id);

-- V2: demo seed data so the API has something to show right after the first start.
-- Illustrative data only (not the real catalogue). Rows are inserted in a fixed order, so on a
-- fresh database the ids are predictable: courses 1-8 and enrollments 1-9 in the order below.
-- Ids are never written explicitly, so the identity sequences stay in step with the table.

INSERT INTO course (code, title, credits, capacity) VALUES
    ('INFT3132', 'Backend Framework. Spring',            5, 25),   -- id 1
    ('INFT2201', 'Data Structures and Algorithms',       5, 30),   -- id 2
    ('HUM1102',  'Philosophy of Science and Technology', 3, 40),   -- id 3
    ('INFT3101', 'Database Systems',                     5, 30),   -- id 4
    ('INFT3141', 'Computer Networks',                    4, 30),   -- id 5
    ('MATH1102', 'Discrete Mathematics',                 4, 40),   -- id 6
    ('INFT4501', 'Cloud Native Systems',                 5,  2),   -- id 7: small on purpose, filled below
    ('INFT4502', 'Information Security',                 4, 35);   -- id 8

-- The course is looked up by its natural key (code), never by a hard-coded id.
INSERT INTO enrollment (student_id, course_id, enrolled_at, status)
SELECT v.student_id, c.id, v.enrolled_at::timestamp, v.status
FROM (VALUES
    (1, 1001, 'INFT3132', '2026-09-01 09:00:00', 'ENROLLED'),
    (2, 1002, 'INFT3132', '2026-09-01 09:05:00', 'ENROLLED'),
    (3, 1003, 'INFT3132', '2026-09-01 09:10:00', 'CANCELLED'),
    (4, 1001, 'INFT2201', '2026-09-02 10:00:00', 'ENROLLED'),
    (5, 1004, 'INFT2201', '2026-09-02 10:30:00', 'ENROLLED'),
    (6, 1001, 'INFT4501', '2026-09-03 11:00:00', 'ENROLLED'),   -- INFT4501 is now full (2 of 2)
    (7, 1002, 'INFT4501', '2026-09-03 11:05:00', 'ENROLLED'),
    (8, 1005, 'INFT4501', '2026-09-03 11:10:00', 'CANCELLED'),  -- cancelled rows do not use a seat
    (9, 1003, 'HUM1102',  '2026-09-04 12:00:00', 'ENROLLED')
) AS v(seq, student_id, code, enrolled_at, status)
JOIN course c ON c.code = v.code
ORDER BY v.seq;

-- course.enrolled_count is a stored counter, so it has to agree with the rows above.
-- Derive it from them instead of typing numbers that could drift.
UPDATE course
SET enrolled_count = (SELECT count(*)
                      FROM enrollment e
                      WHERE e.course_id = course.id AND e.status = 'ENROLLED');

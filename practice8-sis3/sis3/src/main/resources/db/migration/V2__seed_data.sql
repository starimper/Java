INSERT INTO course (code, title, credits, capacity) VALUES
    ('INFT3132', 'Backend Framework. Spring',            5, 25),
    ('INFT2201', 'Data Structures and Algorithms',       5, 30),
    ('HUM1102',  'Philosophy of Science and Technology', 3, 40),
    ('INFT3101', 'Database Systems',                     5, 30),
    ('INFT3141', 'Computer Networks',                    4, 30),
    ('MATH1102', 'Discrete Mathematics',                 4, 40),
    ('INFT4501', 'Cloud Native Systems',                 5,  2),
    ('INFT4502', 'Information Security',                 4, 35);

INSERT INTO enrollment (student_id, course_id, enrolled_at, status)
SELECT v.student_id, c.id, v.enrolled_at::timestamp, v.status
FROM (VALUES
    (1, 1001, 'INFT3132', '2026-09-01 09:00:00', 'ENROLLED'),
    (2, 1002, 'INFT3132', '2026-09-01 09:05:00', 'ENROLLED'),
    (3, 1003, 'INFT3132', '2026-09-01 09:10:00', 'CANCELLED'),
    (4, 1001, 'INFT2201', '2026-09-02 10:00:00', 'ENROLLED'),
    (5, 1004, 'INFT2201', '2026-09-02 10:30:00', 'ENROLLED'),
    (6, 1001, 'INFT4501', '2026-09-03 11:00:00', 'ENROLLED'),
    (7, 1002, 'INFT4501', '2026-09-03 11:05:00', 'ENROLLED'),
    (8, 1005, 'INFT4501', '2026-09-03 11:10:00', 'CANCELLED'),
    (9, 1003, 'HUM1102',  '2026-09-04 12:00:00', 'ENROLLED')
) AS v(seq, student_id, code, enrolled_at, status)
JOIN course c ON c.code = v.code
ORDER BY v.seq;

UPDATE course
SET enrolled_count = (SELECT count(*)
                      FROM enrollment e
                      WHERE e.course_id = course.id AND e.status = 'ENROLLED');

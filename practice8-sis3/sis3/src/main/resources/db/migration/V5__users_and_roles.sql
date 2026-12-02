CREATE TABLE app_user (
    id            BIGSERIAL    PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE user_role (
    user_id BIGINT      NOT NULL REFERENCES app_user (id),
    role    VARCHAR(32) NOT NULL CHECK (role IN ('STUDENT', 'ADMIN')),
    PRIMARY KEY (user_id, role)
);

INSERT INTO app_user (username, password_hash) VALUES
    ('student', '{bcrypt}$2a$10$SidCOGZhaST4YiGdGyWuuuFMwGRQQows6VpgyP/vL1riOgTRLAHmy'),
    ('admin',   '{bcrypt}$2a$10$n7gMs5pK009yj309yX84M.lhh3N2bSrnuOQdEoLp2x0BaSCeJ0/9O');

INSERT INTO user_role (user_id, role) SELECT id, 'STUDENT' FROM app_user WHERE username = 'student';
INSERT INTO user_role (user_id, role) SELECT id, 'ADMIN'   FROM app_user WHERE username = 'admin';

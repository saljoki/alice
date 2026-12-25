-- One check-in per user and day. Missed days are worked out when read (D-61).
CREATE TABLE checkin (
    user_id      BINARY(16)  NOT NULL,
    checkin_date DATE        NOT NULL COMMENT 'In the user''s own time zone',
    stress       TINYINT     NOT NULL,
    mood         TINYINT     NOT NULL,
    recorded_at  DATETIME(6) NOT NULL COMMENT 'UTC, when the user entered it. The newest entry for a day wins',
    saved_at     DATETIME(6) NOT NULL COMMENT 'UTC, when it reached the server',
    PRIMARY KEY (user_id, checkin_date),
    CONSTRAINT ck_checkin_stress CHECK (stress BETWEEN 0 AND 10),
    CONSTRAINT ck_checkin_mood CHECK (mood BETWEEN 0 AND 10)
);

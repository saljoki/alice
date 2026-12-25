-- One row each time an SOS exercise was used. The ID comes from the client, which may send a use again.
CREATE TABLE sos_use (
    user_id          BINARY(16)  NOT NULL,
    id               BINARY(16)  NOT NULL,
    exercise_id      VARCHAR(10) NOT NULL,
    duration_seconds INT         NOT NULL,
    stress_before    TINYINT     NULL COMMENT '0 to 10, if the user gave it',
    stress_after     TINYINT     NULL COMMENT '0 to 10, if the user gave it',
    entry_screen     VARCHAR(40) NOT NULL,
    used_at          DATETIME(6) NOT NULL COMMENT 'UTC',
    PRIMARY KEY (user_id, id)
);

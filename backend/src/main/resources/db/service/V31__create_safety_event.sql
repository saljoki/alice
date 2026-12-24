-- The only record of a safety trigger (D-41). Holds the numbers a rule looked at, so that the decision can be checked
-- after the answers themselves are gone (D-65), and never anything a user wrote.
CREATE TABLE safety_event (
    user_id     BINARY(16)  NOT NULL,
    trigger_id  CHAR(2)     NOT NULL COMMENT 's1 to s4',
    source_key  VARCHAR(64) NOT NULL COMMENT 'What caused it. The same cause is only recorded once',
    occurred_at DATETIME(6) NOT NULL COMMENT 'UTC',
    recorded_at DATETIME(6) NOT NULL COMMENT 'UTC, when it reached the server',
    release_id  VARCHAR(64) NOT NULL COMMENT 'Identifies the thresholds and texts in force',
    shown       VARCHAR(16) NOT NULL,
    opened_from VARCHAR(64) NULL COMMENT 'S4: the screen the user was on',
    inputs      JSON        NULL COMMENT 'S2 and S3: the numbers the rule looked at',
    PRIMARY KEY (user_id, trigger_id, source_key),
    KEY ix_safety_event_latest (user_id, trigger_id, occurred_at)
);

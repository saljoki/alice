-- Usage events from the list in config/analytics.yaml (D-21).
CREATE TABLE analytics_event (
    user_id        BINARY(16)  NOT NULL,
    id             BINARY(16)  NOT NULL,
    name           VARCHAR(40) NOT NULL,
    occurred_at    DATETIME(6) NOT NULL COMMENT 'UTC',
    received_at    DATETIME(6) NOT NULL COMMENT 'UTC',
    reveals_health BOOLEAN     NOT NULL COMMENT 'As listed when the event was recorded',
    properties     JSON        NOT NULL,
    PRIMARY KEY (user_id, id),
    KEY ix_analytics_event_name (name, occurred_at)
);

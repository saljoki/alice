-- What stays when daily values reach the end of their period in config/retention.yaml.
CREATE TABLE checkin_week (
    user_id        BINARY(16)   NOT NULL,
    week_start     DATE         NOT NULL COMMENT 'A Monday',
    checkins       TINYINT      NOT NULL,
    average_stress DECIMAL(4,2) NOT NULL,
    average_mood   DECIMAL(4,2) NOT NULL,
    PRIMARY KEY (user_id, week_start)
);

-- Not about anyone: only counts, and only where enough different people are behind them.
CREATE TABLE analytics_day (
    day    DATE        NOT NULL COMMENT 'UTC',
    name   VARCHAR(40) NOT NULL,
    events INT         NOT NULL,
    PRIMARY KEY (day, name)
);

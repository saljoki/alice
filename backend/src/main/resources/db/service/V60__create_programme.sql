-- One row for each time a user takes the Calm Programme or an add-on. What is open is worked out from the
-- completions, so there is no progress to keep in step.
CREATE TABLE programme_enrolment (
    id                 BINARY(16)  NOT NULL PRIMARY KEY,
    user_id            BINARY(16)  NOT NULL,
    kind               VARCHAR(10) NOT NULL COMMENT 'calm or add_on',
    programme_id       VARCHAR(30) NOT NULL,
    status             VARCHAR(10) NOT NULL COMMENT 'active, paused, finished, or stopped when another add-on replaced it',
    left_plan          BOOLEAN     NOT NULL DEFAULT FALSE COMMENT 'The user moved to another plan. Progress is kept',
    pace               VARCHAR(10) NOT NULL,
    sessions_per_week  TINYINT     NOT NULL,
    allocated_sessions TINYINT     NOT NULL COMMENT 'Sessions per week in the last plan accepted, to notice when that changes',
    started_on         DATE        NOT NULL COMMENT 'Local day on which week 1 opened',
    started_at         DATETIME(6) NOT NULL COMMENT 'UTC',
    ended_at           DATETIME(6) NULL COMMENT 'UTC. Finished or stopped',
    release_id         VARCHAR(60) NOT NULL,
    current_user_id    BINARY(16) GENERATED ALWAYS AS (IF(ended_at IS NULL, user_id, NULL)) VIRTUAL,
    UNIQUE KEY one_at_a_time (current_user_id, kind),
    KEY by_user (user_id, kind, started_at)
);

CREATE TABLE programme_completion (
    user_id          BINARY(16)  NOT NULL,
    completion_id    BINARY(16)  NOT NULL COMMENT 'Chosen by the client, so that a repeated request counts once',
    enrolment_id     BINARY(16)  NOT NULL,
    session_id       VARCHAR(20) NOT NULL,
    title            VARCHAR(100) NOT NULL COMMENT 'As the user saw it. It can depend on their profile at the time',
    activity_id      VARCHAR(10) NULL COMMENT 'Only when the user could choose',
    duration_seconds INT         NOT NULL,
    rating           TINYINT     NULL COMMENT '1 to 5, how the user liked it',
    area_rating      TINYINT     NULL COMMENT '0 to 10, how much the life area of an add-on weighs on the user',
    completed_on     DATE        NOT NULL COMMENT 'Local day',
    completed_at     DATETIME(6) NOT NULL COMMENT 'UTC',
    PRIMARY KEY (user_id, completion_id),
    KEY by_enrolment (user_id, enrolment_id, session_id),
    KEY by_time (user_id, completed_at)
);

CREATE TABLE add_on_decline (
    user_id     BINARY(16)  NOT NULL PRIMARY KEY,
    declined_at DATETIME(6) NOT NULL COMMENT 'UTC. No new offer until the life areas are rated again'
);

-- One row per user who has had a Flexible Plan. Every change to a plan locks it first, so that two requests at once
-- can't both create the week.
CREATE TABLE flexible_plan (
    user_id    BINARY(16)  NOT NULL PRIMARY KEY,
    created_at DATETIME(6) NOT NULL COMMENT 'UTC'
);

CREATE TABLE plan_week (
    id            BINARY(16)  NOT NULL PRIMARY KEY,
    user_id       BINARY(16)  NOT NULL,
    number        INT         NOT NULL COMMENT 'Counts the user''s plan weeks from 1. Weeks away are not counted',
    starts_on     DATE        NOT NULL COMMENT 'In the user''s calendar',
    ends_on       DATE        NOT NULL COMMENT 'Always a Sunday',
    allocation_id BINARY(16)  NOT NULL COMMENT 'The plan it was last built from',
    focus_areas   VARCHAR(40) NOT NULL,
    created_at    DATETIME(6) NOT NULL COMMENT 'UTC',
    CONSTRAINT uq_plan_week_number UNIQUE (user_id, number),
    CONSTRAINT uq_plan_week_start UNIQUE (user_id, starts_on)
);

CREATE TABLE plan_slot (
    id                  BINARY(16)    NOT NULL PRIMARY KEY,
    user_id             BINARY(16)    NOT NULL,
    week_id             BINARY(16)    NOT NULL,
    position            INT           NOT NULL,
    activity_id         VARCHAR(10)   NOT NULL,
    version_id          VARCHAR(30)   NOT NULL,
    pillar              VARCHAR(10)   NOT NULL COMMENT 'What the slot is for. A swap does not change it',
    planned_activity_id VARCHAR(10)   NOT NULL COMMENT 'What the rules chose, before any swap',
    reason              VARCHAR(20)   NOT NULL COMMENT 'Why activity_id is here',
    score               DECIMAL(4, 3) NOT NULL COMMENT 'Of activity_id when it was chosen (D-47)',
    release_id          VARCHAR(60)   NOT NULL COMMENT 'The rules and catalogue in force when it was chosen',
    status              VARCHAR(10)   NOT NULL,
    rating              TINYINT       NULL,
    created_at          DATETIME(6)   NOT NULL COMMENT 'UTC',
    CONSTRAINT fk_plan_slot_week FOREIGN KEY (week_id) REFERENCES plan_week (id),
    CONSTRAINT uq_plan_slot_position UNIQUE (week_id, position),
    CONSTRAINT uq_plan_slot_activity UNIQUE (week_id, activity_id),
    CONSTRAINT ck_plan_slot_rating CHECK (rating BETWEEN 1 AND 5),
    INDEX ix_plan_slot_user (user_id, week_id)
);

-- One row each time the user did an activity, or began one and stopped. The ID comes from the client.
CREATE TABLE activity_session (
    user_id          BINARY(16)  NOT NULL,
    id               BINARY(16)  NOT NULL,
    slot_id          BINARY(16)  NOT NULL COMMENT 'The slot may be gone if the user stopped early and the week was planned again',
    activity_id      VARCHAR(10) NOT NULL,
    stopped_early    BOOLEAN     NOT NULL,
    duration_seconds INT         NOT NULL,
    minutes_walked   INT         NULL,
    done_on          DATE        NOT NULL COMMENT 'In the user''s calendar',
    recorded_at      DATETIME(6) NOT NULL COMMENT 'UTC',
    PRIMARY KEY (user_id, id),
    INDEX ix_activity_session_time (user_id, recorded_at)
);

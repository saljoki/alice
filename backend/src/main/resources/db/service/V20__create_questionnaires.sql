-- One row per user. Every change to a user's questionnaires locks it first, so that two requests can't both finish
-- the same questionnaire or the same set.
CREATE TABLE assessment_progress (
    user_id           BINARY(16) NOT NULL PRIMARY KEY,
    clock_started_on  DATE       NULL COMMENT 'Local day of the PSS-10 that onboarding used. Null until onboarding is finished',
    finished_occasion INT        NULL COMMENT '0 onboarding, 1 week 4, 2 week 8, 3 and up monthly'
);

-- Answers to a questionnaire that isn't finished yet.
CREATE TABLE questionnaire_draft (
    user_id          BINARY(16)  NOT NULL,
    questionnaire_id VARCHAR(40) NOT NULL,
    version          VARCHAR(20) NOT NULL,
    answers          JSON        NOT NULL COMMENT 'Item ID to value',
    started_at       DATETIME(6) NOT NULL COMMENT 'UTC',
    expires_at       DATETIME(6) NOT NULL COMMENT 'UTC. From then on it counts as never started',
    PRIMARY KEY (user_id, questionnaire_id)
);

CREATE TABLE questionnaire_response (
    id               BINARY(16)  NOT NULL PRIMARY KEY,
    user_id          BINARY(16)  NOT NULL,
    questionnaire_id VARCHAR(40) NOT NULL,
    version          VARCHAR(20) NOT NULL,
    release_id       VARCHAR(60) NOT NULL,
    occasion         INT         NOT NULL COMMENT '0 onboarding, 1 week 4, 2 week 8, 3 and up monthly',
    completed_at     DATETIME(6) NOT NULL COMMENT 'UTC',
    completed_on     DATE        NOT NULL COMMENT 'The same moment as a local day of the user',
    answers          JSON        NULL COMMENT 'Item ID to value. Always null for the safety question (D-41), and for all once the retention period is over',
    UNIQUE KEY one_a_day (user_id, questionnaire_id, completed_on)
);

CREATE TABLE questionnaire_score (
    response_id  BINARY(16)  NOT NULL,
    score_key    VARCHAR(40) NOT NULL,
    user_id      BINARY(16)  NOT NULL,
    value        INT         NOT NULL,
    version      VARCHAR(20) NOT NULL COMMENT 'Of the scoring key that gave this value',
    release_id   VARCHAR(60) NOT NULL,
    completed_at DATETIME(6) NOT NULL COMMENT 'UTC',
    PRIMARY KEY (response_id, score_key),
    KEY by_user (user_id, score_key, completed_at)
);

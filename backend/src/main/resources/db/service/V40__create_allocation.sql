-- Every decision of the allocation rules, with what they looked at, so that it can be explained after the raw answers
-- are gone (D-65). Some decisions are also an offer to the user.
CREATE TABLE allocation (
    seq          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id      BINARY(16)   NOT NULL,
    id           BINARY(16)   NOT NULL,
    occasion     VARCHAR(20)  NOT NULL COMMENT 'Which questionnaires led to it: onboarding, week_4, week_8 or monthly',
    inputs       JSON         NOT NULL,
    rules        JSON         NOT NULL COMMENT 'Each rule that applied, the values it looked at and its outcome',
    result       JSON         NOT NULL,
    release_id   VARCHAR(100) NOT NULL,
    decided_at   DATETIME(6)  NOT NULL COMMENT 'UTC',
    offer_status VARCHAR(20)  NOT NULL COMMENT 'none, open, accepted, changed, declined or replaced',
    offer_reason VARCHAR(20)  NULL COMMENT 'first or reassessment',
    shown_at     DATETIME(6)  NULL COMMENT 'UTC. When the app first asked for the offer',
    closed_at    DATETIME(6)  NULL COMMENT 'UTC. When the user answered, or a newer decision replaced the offer',
    UNIQUE KEY allocation_id (id),
    KEY allocation_user (user_id, seq),
    -- At most one open offer and one onboarding decision per user, also when two requests arrive at once.
    UNIQUE KEY allocation_one_open_offer ((IF(offer_status = 'open', user_id, NULL))),
    UNIQUE KEY allocation_one_onboarding ((IF(occasion = 'onboarding', user_id, NULL)))
);

-- What the user chose, one row per choice. The newest row is the plan in force, so there is always exactly one.
CREATE TABLE allocation_choice (
    seq               BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id           BINARY(16)  NOT NULL,
    allocation_id     BINARY(16)  NOT NULL COMMENT 'The offer answered, or the newest decision for a change in settings',
    made_by           VARCHAR(20) NOT NULL COMMENT 'accept, decline or settings',
    plan              VARCHAR(20) NOT NULL,
    focus_areas       JSON        NOT NULL,
    pace              VARCHAR(20) NOT NULL,
    days_per_week     TINYINT     NOT NULL COMMENT 'The time commitment that sessions_per_week was worked out from',
    sessions_per_week TINYINT     NOT NULL,
    minutes_per_day   SMALLINT    NOT NULL,
    chosen_at         DATETIME(6) NOT NULL COMMENT 'UTC',
    KEY allocation_choice_user (user_id, seq)
);

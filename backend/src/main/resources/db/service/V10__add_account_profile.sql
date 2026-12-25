-- Facts from "About you" (D-30, D-43, D-66). Height and weight are never stored, only the BMI made from them.
ALTER TABLE account
    ADD COLUMN birth_year             SMALLINT      NOT NULL,
    ADD COLUMN time_zone              VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    ADD COLUMN sex                    VARCHAR(20)   CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN days_per_week          TINYINT       NULL,
    ADD COLUMN minutes_per_day        SMALLINT      NULL,
    ADD COLUMN willing_to_follow_plan BOOLEAN       NULL,
    ADD COLUMN bmi                    DECIMAL(4, 1) NULL,
    ADD COLUMN deletion_requested_at  DATETIME(6)   NULL COMMENT 'UTC. The account is locked from then on',
    ADD INDEX ix_account_deletion (deletion_requested_at);

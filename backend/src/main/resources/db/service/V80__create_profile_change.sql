-- Answers from "About you" that were replaced by others, one row for each change (M2-4). Only added to, never updated.
-- Empty columns are answers that stayed the same. The BMI isn't here: nobody needs a history of someone's weight, and
-- every plan decision keeps the BMI it looked at (D-65).
CREATE TABLE profile_change (
    id                     BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id                BINARY(16)  NOT NULL,
    changed_at             DATETIME(6) NOT NULL COMMENT 'UTC. The answers in this row held until then',
    sex                    VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NULL,
    days_per_week          TINYINT     NULL,
    minutes_per_day        SMALLINT    NULL,
    willing_to_follow_plan BOOLEAN     NULL,
    KEY ix_profile_change_user (user_id, id),
    KEY ix_profile_change_time (changed_at)
);

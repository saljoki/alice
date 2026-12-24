-- What each user agreed to and withdrew (D-32). Rows are only ever added. The latest one per type counts. They stay
-- after the account is deleted, as proof (D-63), so there is no foreign key.
CREATE TABLE consent_entry (
    id              BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id         BINARY(16)  NOT NULL,
    type            VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    given           BOOLEAN     NOT NULL,
    wording_version VARCHAR(50) NOT NULL,
    channel         VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    decided_at      DATETIME(6) NOT NULL COMMENT 'UTC',
    INDEX ix_consent_entry_user_type (user_id, type, id),
    INDEX ix_consent_entry_withdrawn (given, decided_at)
);

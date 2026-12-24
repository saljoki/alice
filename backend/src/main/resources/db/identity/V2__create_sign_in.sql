-- One live code per holder. For sign-in the holder is the address itself, for a change of address the user ID.
CREATE TABLE one_time_code (
    purpose    VARCHAR(20)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    holder     VARCHAR(254) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    email      VARCHAR(254) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT 'Where the code was sent',
    code_hash  BINARY(32)   NOT NULL COMMENT 'HMAC-SHA-256 with a secret that is not in the database',
    tries_left TINYINT      NOT NULL,
    expires_at DATETIME(6)  NOT NULL COMMENT 'UTC',
    PRIMARY KEY (purpose, holder),
    INDEX ix_one_time_code_expires (expires_at)
);

-- An address that was confirmed but has no account yet. Its user_id is reserved here, so that a sign-up that failed
-- halfway carries on with the same ID.
CREATE TABLE pending_signup (
    email      VARCHAR(254) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL PRIMARY KEY,
    user_id    BINARY(16)   NOT NULL,
    token_hash BINARY(32)   NOT NULL COMMENT 'SHA-256',
    expires_at DATETIME(6)  NOT NULL COMMENT 'UTC',
    CONSTRAINT uq_pending_signup_user UNIQUE (user_id),
    CONSTRAINT uq_pending_signup_token UNIQUE (token_hash),
    INDEX ix_pending_signup_expires (expires_at),
    CONSTRAINT ck_pending_signup_email_lower CHECK (email = LOWER(email))
);

CREATE TABLE user_session (
    token_hash       BINARY(32)  NOT NULL PRIMARY KEY COMMENT 'SHA-256',
    user_id          BINARY(16)  NOT NULL,
    authenticated_at DATETIME(6) NOT NULL COMMENT 'UTC',
    last_used_at     DATETIME(6) NOT NULL COMMENT 'UTC, written at most once an hour',
    INDEX ix_user_session_user (user_id)
);

-- Counts per fixed window. The key is a keyed hash, so no address or IP address is stored here.
CREATE TABLE rate_limit (
    key_hash       BINARY(32)  NOT NULL,
    window_ends_at DATETIME(6) NOT NULL COMMENT 'UTC',
    used           INT         NOT NULL,
    PRIMARY KEY (key_hash, window_ends_at),
    INDEX ix_rate_limit_window (window_ends_at)
);

-- For the notice to, and deletion of, inactive accounts. Sessions can't tell: they are gone long before that.
ALTER TABLE account_identity
    ADD COLUMN last_active_at DATETIME(6) NOT NULL COMMENT 'UTC, written at most once an hour';

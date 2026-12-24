-- Exact comparison (utf8mb4_bin): the default collation treats é and e as equal, so one person's address could
-- match another's account. The check rejects addresses that were not lower-cased first.
CREATE TABLE account_identity (
    user_id    BINARY(16)  NOT NULL PRIMARY KEY,
    email      VARCHAR(254) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    created_at DATETIME(6) NOT NULL COMMENT 'UTC',
    CONSTRAINT uq_account_identity_email UNIQUE (email),
    CONSTRAINT ck_account_identity_email_lower CHECK (email = LOWER(email))
);

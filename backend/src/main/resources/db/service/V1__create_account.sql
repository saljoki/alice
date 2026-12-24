-- user_id is the only link to the identity schema. There is no foreign key, because neither database user can
-- see the other schema.
CREATE TABLE account (
    user_id    BINARY(16)  NOT NULL PRIMARY KEY,
    created_at DATETIME(6) NOT NULL COMMENT 'UTC'
);

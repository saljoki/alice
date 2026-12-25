-- Every account whose deletion has begun. The row stays behind as the marker that it happened (D-63).
CREATE TABLE account_deletion (
    user_id      BINARY(16)  NOT NULL PRIMARY KEY,
    started_at   DATETIME(6) NOT NULL COMMENT 'UTC. From here on the deletion is certain and is repeated until it succeeds',
    completed_at DATETIME(6) NULL COMMENT 'UTC. Set last, when nothing else about the user is left',
    KEY ix_account_deletion_completed (completed_at)
);

-- Who has been told that their unused account will be deleted. Removed when they come back.
CREATE TABLE inactivity_notice (
    user_id BINARY(16)  NOT NULL PRIMARY KEY,
    sent_at DATETIME(6) NOT NULL COMMENT 'UTC'
);

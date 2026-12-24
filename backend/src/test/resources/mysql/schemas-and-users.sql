-- Two schemas, two users, no shared grants (D-15). Staging and production must match this (M0-3).
CREATE DATABASE identity;
CREATE DATABASE service;

CREATE USER 'identity_app'@'%' IDENTIFIED BY 'test-only';
CREATE USER 'service_app'@'%' IDENTIFIED BY 'test-only';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON identity.* TO 'identity_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON service.* TO 'service_app'@'%';

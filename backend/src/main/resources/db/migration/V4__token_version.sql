-- MM-104: changing the password ends other logins.
ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;
-- MM-132: a session can be started to practise chosen skills or claims.
ALTER TABLE sessions ADD COLUMN focus TEXT[] NOT NULL DEFAULT '{}';
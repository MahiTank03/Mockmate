-- MM-103: the daily cap must not reset when sessions are deleted.
CREATE TABLE session_usage (
    user_id           UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    local_date        DATE NOT NULL,
    sessions_created  INT  NOT NULL CHECK (sessions_created >= 0),
    PRIMARY KEY (user_id, local_date)
);

-- Count the sessions that already exist.
INSERT INTO session_usage (user_id, local_date, sessions_created)
SELECT user_id, local_date, count(*) FROM sessions GROUP BY user_id, local_date;
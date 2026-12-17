-- Rows each user still has. After a delete, the matching column must be 0 for that user,
-- and every other user's numbers must not change.
SELECT u.email,
       (SELECT count(*) FROM resumes r WHERE r.user_id = u.id) AS resumes,
       (SELECT count(*) FROM claims c JOIN resumes r ON r.id = c.resume_id WHERE r.user_id = u.id) AS claims,
       (SELECT count(*) FROM sessions s WHERE s.user_id = u.id) AS sessions,
       (SELECT count(*) FROM turns t JOIN sessions s ON s.id = t.session_id WHERE s.user_id = u.id) AS turns,
       (SELECT count(*) FROM claim_status cs JOIN sessions s ON s.id = cs.session_id WHERE s.user_id = u.id) AS claim_results
  FROM users u
 ORDER BY u.email;

-- Rows that belong to nobody. Both numbers must be 0.
SELECT (SELECT count(*) FROM sessions s LEFT JOIN users u ON u.id = s.user_id WHERE u.id IS NULL) AS sessions_without_user,
       (SELECT count(*) FROM claims c LEFT JOIN resumes r ON r.id = c.resume_id WHERE r.id IS NULL) AS claims_without_resume;
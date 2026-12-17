package com.mockmate.account;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mockmate.common.ApiException;

@Service
public class SessionDeletionService {
    private final JdbcTemplate jdbc;

    public SessionDeletionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Always by id AND owner: a foreign id looks exactly like a missing one. */
    @Transactional
    public void deleteOne(UUID userId, UUID sessionId) {
        int rows = jdbc.update("DELETE FROM sessions WHERE id = ? AND user_id = ?", sessionId, userId);
        if (rows == 0) {
            throw ApiException.notFound();
        }
    }

    /** Returns how many sessions were removed. */
    @Transactional
    public int deleteAll(UUID userId) {
        return jdbc.update("DELETE FROM sessions WHERE user_id = ?", userId);
    }
}
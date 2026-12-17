package com.mockmate.account;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import com.mockmate.common.ApiException;

class SessionDeletionServiceTest {
    private static final String ONE = "DELETE FROM sessions WHERE id = ? AND user_id = ?";
    private static final String ALL = "DELETE FROM sessions WHERE user_id = ?";

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final SessionDeletionService service = new SessionDeletionService(jdbc);
    private final UUID userId = UUID.randomUUID();
    private final UUID sessionId = UUID.randomUUID();

    @Test
    void deleteOneRemovesTheOwnersSession() {
        when(jdbc.update(ONE, sessionId, userId)).thenReturn(1);
        service.deleteOne(userId, sessionId);
        verify(jdbc).update(ONE, sessionId, userId);
    }

    @Test
    void deleteOneOfSomeoneElsesSessionIsNotFound() {
        UUID stranger = UUID.randomUUID();
        // The query carries the caller's id, so a session owned by someone else matches no row.
        when(jdbc.update(ONE, sessionId, userId)).thenReturn(1);

        ApiException e = assertThrows(ApiException.class, () -> service.deleteOne(stranger, sessionId));
        assertThat(e.status()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(jdbc).update(ONE, sessionId, stranger);
        verifyNoMoreInteractions(jdbc);
    }

    @Test
    void deleteAllOnlyTouchesTheCallersSessions() {
        when(jdbc.update(ALL, userId)).thenReturn(3);
        assertThat(service.deleteAll(userId)).isEqualTo(3);
        verify(jdbc).update(ALL, userId);
        verifyNoMoreInteractions(jdbc);
    }

    @Test
    void deleteAllWithNoSessionsIsFine() {
        assertThat(service.deleteAll(userId)).isZero();
    }
}
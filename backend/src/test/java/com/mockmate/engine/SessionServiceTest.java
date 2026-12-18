package com.mockmate.engine;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import com.mockmate.resume.Resume;
import com.mockmate.resume.ResumeRepository;

class SessionServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private static final java.sql.Date TODAY = java.sql.Date.valueOf(LocalDate.of(2026, 12, 17));

    private final UserRepository users = mock(UserRepository.class);
    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final UUID userId = UUID.randomUUID();

    private SessionService service(long budget) {
        return new SessionService(users, resumes, jdbc, Clock.fixed(NOW, ZoneOffset.UTC), budget);
    }

    @BeforeEach
    void setUp() {
        User user = User.newStudent("mahi@example.com", "hash", "v1", "Asia/Kolkata", NOW);
        Resume resume = mock(Resume.class);
        when(resume.isConfirmed()).thenReturn(true);
        when(resume.getId()).thenReturn(UUID.randomUUID());
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(resumes.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(resume));
    }

    private void usedToday(int count) {
        when(jdbc.queryForObject(eq(SessionService.USED_TODAY), eq(Integer.class), eq(userId), eq(TODAY)))
                .thenReturn(count);
    }

    private void aiCallsInLast24Hours(long count) {
        when(jdbc.queryForObject(eq(SessionService.AI_CALLS_24H), eq(Long.class))).thenReturn(count);
    }

    @Test
    void todayShowsTheCounter() {
        usedToday(2);
        assertThat(service(0).today(userId).used()).isEqualTo(2);
    }

    @Test
    void creatingASessionCountsIt() {
        usedToday(1);
        assertThat(service(0).create(userId, "hr", "beginner").remaining()).isEqualTo(1);
        verify(jdbc).update(eq(SessionService.COUNT_UP), eq(userId), eq(TODAY));
    }

    @Test
    void theFourthSessionIsRefusedAndNotCounted() {
        usedToday(3);
        ApiException e = assertThrows(ApiException.class, () -> service(0).create(userId, "hr", "beginner"));
        assertThat(e.status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        verify(jdbc, never()).update(eq(SessionService.COUNT_UP), any(), any());
    }

    @Test
    void whenTheDaysAiBudgetIsUsedUpNoNewSessionStarts() {
        usedToday(0);
        aiCallsInLast24Hours(85);

        ApiException e = assertThrows(ApiException.class, () -> service(85).create(userId, "hr", "beginner"));

        assertThat(e.status()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(e.code()).isEqualTo("ai_budget");
        verify(jdbc, never()).update(eq(SessionService.COUNT_UP), any(), any());
    }

    @Test
    void justUnderTheBudgetASessionStarts() {
        usedToday(0);
        aiCallsInLast24Hours(84);

        assertThat(service(85).create(userId, "hr", "beginner").remaining()).isEqualTo(2);
    }

    @Test
    void aBudgetOfZeroMeansNoCheckAtAll() {
        usedToday(0);

        service(0).create(userId, "hr", "beginner");

        verify(jdbc, never()).queryForObject(eq(SessionService.AI_CALLS_24H), eq(Long.class));
    }
}
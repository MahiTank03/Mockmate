package com.mockmate.engine;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class SessionDateTest {
    @Test
    void usesTheUsersMidnight() {
        assertEquals(LocalDate.of(2026, 12, 15),
                SessionService.localDate(Instant.parse("2026-12-14T19:00:00Z"), "Asia/Kolkata"));
    }
}
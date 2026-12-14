package com.mockmate.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

import static com.mockmate.engine.ClaimStatus.CONTRADICTED;
import static com.mockmate.engine.ClaimStatus.SUPPORTED;
import static com.mockmate.engine.ClaimStatus.UNTESTED;
import static com.mockmate.engine.ClaimStatus.VAGUE;

class ClaimStatusTest {
    @Test
    void contradictedAlwaysWins() {
        assertEquals(CONTRADICTED, VAGUE.merge(CONTRADICTED));
        assertEquals(CONTRADICTED, SUPPORTED.merge(CONTRADICTED));
        assertEquals(CONTRADICTED, CONTRADICTED.merge(SUPPORTED));
    }

    @Test
    void latestOfSupportedOrVagueWins() {
        assertEquals(VAGUE, UNTESTED.merge(VAGUE));
        assertEquals(SUPPORTED, VAGUE.merge(SUPPORTED));
        assertEquals(VAGUE, SUPPORTED.merge(VAGUE));
    }

    @Test
    void untestedChangesNothing() {
        assertEquals(VAGUE, VAGUE.merge(UNTESTED));
    }
}
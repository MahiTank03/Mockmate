package com.mockmate.engine;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class DashboardServiceTest {
    @Test
    void underThreeSessionsIsEarlyData() {
        DashboardService.Readiness r = DashboardService.readiness(List.of(4.0, 6.0));
        assertThat(r.label()).isEqualTo("Early data");
        assertThat(r.text()).contains("Based on 2 sessions").contains("Complete 1 more");
        assertThat(DashboardService.readiness(List.of(5.0)).text()).contains("Based on 1 session.");
    }

    @Test
    void fromThreeSessionsItShowsATrend() {
        assertThat(DashboardService.readiness(List.of(4.0, 4.0, 4.0, 7.0, 7.0, 7.0)).label()).isEqualTo("Improving");
        assertThat(DashboardService.readiness(List.of(7.0, 7.0, 7.0, 4.0, 4.0, 4.0)).label()).isEqualTo("Slipping");
        assertThat(DashboardService.readiness(List.of(5.0, 5.2, 5.0, 5.1)).label()).isEqualTo("Steady");
        assertThat(DashboardService.readiness(List.of(4.0, 5.0, 6.0)).label()).isEqualTo("Improving");
    }

    @Test
    void averageNoteComparesWithTheAverageBefore() {
        assertThat(DashboardService.averageNote(List.of(5.0))).isEqualTo("From your first session");
        assertThat(DashboardService.averageNote(List.of(4.0, 6.0))).isEqualTo("Up from 4.0");
        assertThat(DashboardService.averageNote(List.of(8.0, 4.0))).isEqualTo("Down from 8.0");
        assertThat(DashboardService.averageNote(List.of(5.0, 5.0))).isEqualTo("Same as before");
    }
}
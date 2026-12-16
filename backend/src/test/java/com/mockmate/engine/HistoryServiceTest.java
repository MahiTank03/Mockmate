package com.mockmate.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;

import com.mockmate.common.ApiException;

class HistoryServiceTest {
    @Test
    void acceptsNoFiltersAndKnownFilters() {
        assertThatCode(() -> HistoryService.validate(null, null)).doesNotThrowAnyException();
        assertThatCode(() -> HistoryService.validate("", 0)).doesNotThrowAnyException();
        assertThatCode(() -> HistoryService.validate("project", 30)).doesNotThrowAnyException();
    }

    @Test
    void rejectsUnknownRoundOrTimeRange() {
        assertThatThrownBy(() -> HistoryService.validate("evil", null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> HistoryService.validate("hr", 5)).isInstanceOf(ApiException.class);
    }

    @Test
    void pagingStartsAtTheFirstPage() {
        assertThat(HistoryService.offset(-2)).isZero();
        assertThat(HistoryService.offset(1)).isZero();
        assertThat(HistoryService.offset(3)).isEqualTo(2 * HistoryService.PAGE_SIZE);
    }
}
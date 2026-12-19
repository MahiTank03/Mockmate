package com.mockmate.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class ExportSelectionTest {
    private record Item(String id, UUID user) {}

    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();

    private List<Item> items() {
        List<Item> list = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            list.add(new Item("a" + i, a));
        }
        for (int i = 0; i < 4; i++) {
            list.add(new Item("b" + i, b));
        }
        return list;
    }

    @Test
    void noStudentGetsMoreThanTheLimit() {
        List<Item> picked = ExportSelection.pick(items(), Item::user, 3, 100, 1L);

        assertThat(picked.stream().filter(i -> i.user().equals(a))).hasSize(3);
        assertThat(picked.stream().filter(i -> i.user().equals(b))).hasSize(3);
    }

    @Test
    void theTotalIsCapped() {
        assertThat(ExportSelection.pick(items(), Item::user, 10, 5, 1L)).hasSize(5);
    }

    @Test
    void theSameSeedGivesTheSameChoice() {
        assertThat(ExportSelection.pick(items(), Item::user, 3, 100, 7L))
                .isEqualTo(ExportSelection.pick(items(), Item::user, 3, 100, 7L));
    }

    @Test
    void anEmptyListGivesNothing() {
        assertThat(ExportSelection.pick(List.<Item>of(), Item::user, 3, 10, 1L)).isEmpty();
    }
}
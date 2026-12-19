package com.mockmate.study;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;

/** A random but repeatable choice of answers: at most perUser from each student and at most max in total. */
final class ExportSelection {
    private ExportSelection() {}

    static <T> List<T> pick(List<T> items, Function<T, UUID> user, int perUser, int max, long seed) {
        List<T> shuffled = new ArrayList<>(items);
        Collections.shuffle(shuffled, new Random(seed));
        Map<UUID, Integer> taken = new HashMap<>();
        List<T> picked = new ArrayList<>();
        for (T item : shuffled) {
            if (picked.size() >= max) {
                break;
            }
            int already = taken.getOrDefault(user.apply(item), 0);
            if (already < perUser) {
                taken.put(user.apply(item), already + 1);
                picked.add(item);
            }
        }
        return picked;
    }
}
package com.mockmate.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.mockmate.ai.LlmException;
import com.mockmate.ai.LlmProvider;

/** Returns the given replies in order. When they run out, it acts like an AI that is offline. */
class FakeLlmProvider implements LlmProvider {
    private final Deque<String> replies = new ArrayDeque<>();
    final List<Request> requests = new ArrayList<>();

    FakeLlmProvider(String... scripted) {
        replies.addAll(List.of(scripted));
    }

    @Override
    public String name() {
        return "fake";
    }

    @Override
    public String model() {
        return "fake";
    }

    @Override
    public Response generate(Request request) {
        requests.add(request);
        String next = replies.poll();
        if (next == null) {
            throw new LlmException("No AI in this test.");
        }
        return new Response(next, null, null);
    }
}
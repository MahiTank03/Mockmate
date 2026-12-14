package com.mockmate.engine;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.common.ApiException;

@RestController
@RequestMapping("/api/v1/sessions/{id}")
public class InterviewController {
    public record Answer(String answer, String clientTurnId) {}

    private final InterviewService interviews;

    public InterviewController(InterviewService interviews) {
        this.interviews = interviews;
    }

    @GetMapping
    public InterviewView view(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                              @PathVariable("id") String id) {
        return interviews.view(caller.id(), sessionId(id));
    }

    @PostMapping("/begin")
    public InterviewView begin(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                               @PathVariable("id") String id) {
        return interviews.begin(caller.id(), sessionId(id));
    }

    @PostMapping("/answers")
    public InterviewView answer(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                @PathVariable("id") String id, @RequestBody Answer body) {
        return interviews.answer(caller.id(), sessionId(id), body.answer(), optionalId(body.clientTurnId()));
    }

    @PostMapping("/skip")
    public InterviewView skip(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                              @PathVariable("id") String id) {
        return interviews.skip(caller.id(), sessionId(id));
    }

    @PostMapping("/finish")
    public InterviewView finish(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                @PathVariable("id") String id) {
        return interviews.finish(caller.id(), sessionId(id));
    }

    private static UUID sessionId(String raw) {
        UUID id = optionalId(raw);
        if (id == null) {
            throw ApiException.notFound();
        }
        return id;
    }

    private static UUID optionalId(String raw) {
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
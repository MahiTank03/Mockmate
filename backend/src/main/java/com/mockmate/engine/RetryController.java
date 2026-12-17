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
public class RetryController {
    public record RetryBody(UUID turnId, String answer, UUID clientTurnId) {}

    private final RetryService retries;

    public RetryController(RetryService retries) {
        this.retries = retries;
    }

    @PostMapping("/retry")
    public RetryService.Attempt retry(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                      @PathVariable("id") String id, @RequestBody RetryBody body) {
        if (body.turnId() == null) {
            throw ApiException.notFound();
        }
        return retries.retry(caller.id(), parse(id), body.turnId(), body.answer(), body.clientTurnId());
    }

    @GetMapping("/retries")
    public RetryService.Retries list(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                     @PathVariable("id") String id) {
        return retries.list(caller.id(), parse(id));
    }

    private static UUID parse(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw ApiException.notFound();
        }
    }
}
package com.mockmate.account;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.common.ApiException;

@RestController
@RequestMapping("/api/v1/sessions")
public class SessionDeletionController {
    private final SessionDeletionService sessions;

    public SessionDeletionController(SessionDeletionService sessions) {
        this.sessions = sessions;
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAll(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        sessions.deleteAll(caller.id());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOne(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                          @PathVariable("id") String id) {
        sessions.deleteOne(caller.id(), parse(id));
    }

    /** A malformed id looks exactly like a missing one. */
    private static UUID parse(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            throw ApiException.notFound();
        }
    }
}
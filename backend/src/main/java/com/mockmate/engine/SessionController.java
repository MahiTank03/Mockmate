package com.mockmate.engine;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/sessions")
public class SessionController {
    /** focus is optional: skills or claims to ask about first. */
    public record NewSession(String roundType, String difficulty, List<String> focus) {}

    private final SessionService sessions;

    public SessionController(SessionService sessions) {
        this.sessions = sessions;
    }

    @GetMapping("/today")
    public SessionService.Today today(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        return sessions.today(caller.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionService.Created create(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                         @RequestBody NewSession body) {
        return sessions.create(caller.id(), body.roundType(), body.difficulty(), body.focus());
    }
}
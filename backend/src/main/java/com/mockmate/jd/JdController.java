package com.mockmate.jd;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;

@RestController
@RequestMapping("/api/v1/jd")
public class JdController {
    public record MatchRequest(String text) {}

    private final JdMatchService service;

    public JdController(JdMatchService service) {
        this.service = service;
    }

    @PostMapping("/match")
    public JdMatcher.Result match(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                  @RequestBody MatchRequest body) {
        return service.match(caller.id(), body.text());
    }
}
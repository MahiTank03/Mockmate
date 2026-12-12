package com.mockmate.profile;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;

@RestController
@RequestMapping("/api/v1/me")
public class MeController {
    private final UserRepository users;

    public MeController(UserRepository users) {
        this.users = users;
    }

    @GetMapping
    public MeResponse me(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        // A valid token for a deleted account must not work.
        return users.findById(caller.id())
                .map(MeResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized",
                        "Please log in to continue."));
    }
}
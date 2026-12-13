package com.mockmate.profile;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/me")
public class MeController {
    private final ProfileService profile;

    public MeController(ProfileService profile) {
        this.profile = profile;
    }

    @GetMapping
    public MeResponse me(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        return MeResponse.from(profile.get(caller.id()));
    }

    @PutMapping
    public MeResponse update(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                             @Valid @RequestBody UpdateProfileRequest request) {
        return MeResponse.from(profile.updateProfile(caller.id(), request));
    }

    @PostMapping("/consent")
    public MeResponse consent(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                              @Valid @RequestBody ConsentRequest request) {
        return MeResponse.from(profile.giveConsent(caller.id(), request));
    }

    @PostMapping("/onboarding/finish")
    public MeResponse finishOnboarding(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller) {
        return MeResponse.from(profile.finishOnboarding(caller.id()));
    }
}
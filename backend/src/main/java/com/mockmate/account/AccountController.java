package com.mockmate.account;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.auth.AuthFilter;
import com.mockmate.auth.AuthenticatedUser;
import com.mockmate.auth.SessionCookies;
import com.mockmate.auth.TokenService;
import com.mockmate.profile.MeResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/me")
public class AccountController {
    private final AccountService account;
    private final SessionCookies cookies;
    private final TokenService tokens;

    public AccountController(AccountService account, SessionCookies cookies, TokenService tokens) {
        this.account = account;
        this.cookies = cookies;
        this.tokens = tokens;
    }

    @PutMapping("/research")
    public MeResponse research(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                               @Valid @RequestBody ResearchRequest body) {
        return MeResponse.from(account.setResearchConsent(caller.id(), body.enabled()));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                               @Valid @RequestBody ChangePasswordRequest body,
                                               HttpServletRequest http) {
        int version = account.changePassword(caller.id(), body.currentPassword(), body.newPassword(),
                http.getRemoteAddr());
        String token = tokens.issue(caller.id(), caller.role(), version);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.issue(token)).build();
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(@RequestAttribute(AuthFilter.USER_ATTR) AuthenticatedUser caller,
                                              @Valid @RequestBody DeleteAccountRequest body, HttpServletRequest http) {
        account.deleteAccount(caller.id(), body.password(), http.getRemoteAddr());
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear()).build();
    }
}
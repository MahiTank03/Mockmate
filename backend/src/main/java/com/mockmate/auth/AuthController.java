package com.mockmate.auth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mockmate.profile.MeResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final RegistrationService registration;
    private final LoginService loginService;
    private final TokenService tokens;
    private final SessionCookies cookies;

    public AuthController(RegistrationService registration, LoginService loginService,
                          TokenService tokens, SessionCookies cookies) {
        this.registration = registration;
        this.loginService = loginService;
        this.tokens = tokens;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        User user = registration.register(request);
        return new RegisterResponse(user.getId(), user.getEmail());
    }

    @PostMapping("/login")
    public ResponseEntity<MeResponse> login(@Valid @RequestBody LoginRequest request,
                                            HttpServletRequest http) {
        User user = loginService.login(request.email(), request.password(), http.getRemoteAddr());
        String token = tokens.issue(user.getId(), user.getRole(), user.getTokenVersion());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookies.issue(token))
                .body(MeResponse.from(user));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clear())
                .build();
    }
}
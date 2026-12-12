package com.mockmate.auth;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class SessionCookies {
    public static final String NAME = "mm_session";

    private final boolean secure;
    private final Duration maxAge;

    public SessionCookies(@Value("${mockmate.auth.cookie-secure:false}") boolean secure,
                          @Value("${mockmate.auth.token-minutes:60}") long tokenMinutes) {
        this.secure = secure;
        this.maxAge = Duration.ofMinutes(tokenMinutes);
    }

    /** Value for the Set-Cookie header that logs the user in. */
    public String issue(String token) {
        return build(token, maxAge);
    }

    /** Value for the Set-Cookie header that logs the user out. */
    public String clear() {
        return build("", Duration.ZERO);
    }

    private String build(String value, Duration age) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/api")
                .maxAge(age)
                .build()
                .toString();
    }
}
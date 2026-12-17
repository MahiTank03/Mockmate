package com.mockmate.auth;

import com.mockmate.support.MutableClock;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AuthFilterTest {
    private static final String SECRET = "unit-test-secret-that-is-long-enough-123456";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-12T10:00:00Z"));
    private final TokenService tokens = new TokenService(SECRET, 60, clock);
    private int currentVersion = 0;
    private final AuthFilter filter = new AuthFilter(tokens, id -> java.util.Optional.of(currentVersion));

    private MockHttpServletRequest request(String path) {
        MockHttpServletRequest r = new MockHttpServletRequest("GET", path);
        r.setServletPath(path);
        return r;
    }

    private MockFilterChain run(MockHttpServletRequest req, MockHttpServletResponse res) throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(req, res, chain);
        return chain;
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/logout",
            "/api/v1/meta", "/actuator/health"})
    void publicPathsPassWithoutLogin(String path) throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = run(request(path), res);
        assertThat(chain.getRequest()).isNotNull();
        assertThat(res.getStatus()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/me", "/api/v1/auth/login/", "/api/v1/auth/loginx", "/api/v1/auth",
            "/api/v1/meta/x", "/actuator/env", "/api/v1/anything-new", "/"})
    void everythingElseIsBlockedWithoutLogin(String path) throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = run(request(path), res);
        assertThat(chain.getRequest()).isNull();
        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getContentAsString()).contains("\"code\":\"unauthorized\"");
    }

    @Test
    void validCookieLetsTheRequestThroughAndSetsTheUser() throws Exception {
        UUID id = UUID.randomUUID();
        MockHttpServletRequest req = request("/api/v1/me");
        req.setCookies(new Cookie(SessionCookies.NAME, tokens.issue(id, "student")));
        MockHttpServletResponse res = new MockHttpServletResponse();

        MockFilterChain chain = run(req, res);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(req.getAttribute(AuthFilter.USER_ATTR)).isEqualTo(new AuthenticatedUser(id, "student"));
    }

    @Test
    void garbageCookieIsBlocked() throws Exception {
        MockHttpServletRequest req = request("/api/v1/me");
        req.setCookies(new Cookie(SessionCookies.NAME, "garbage"));
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertThat(run(req, res).getRequest()).isNull();
        assertThat(res.getStatus()).isEqualTo(401);
    }

    @Test
    void expiredCookieIsBlocked() throws Exception {
        String token = tokens.issue(UUID.randomUUID(), "student");
        clock.advance(Duration.ofMinutes(61));
        MockHttpServletRequest req = request("/api/v1/me");
        req.setCookies(new Cookie(SessionCookies.NAME, token));
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertThat(run(req, res).getRequest()).isNull();
        assertThat(res.getStatus()).isEqualTo(401);
    }

    @Test
    void anOldTokenIsBlockedAfterAPasswordChange() throws Exception {
        MockHttpServletRequest req = request("/api/v1/me");
        req.setCookies(new Cookie(SessionCookies.NAME, tokens.issue(UUID.randomUUID(), "student", 0)));
        currentVersion = 1;
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertThat(run(req, res).getRequest()).isNull();
        assertThat(res.getStatus()).isEqualTo(401);
    }

    @Test
    void pathParametersAreCutLikeSpringDoes() {
        assertThat(AuthFilter.isPublic("/api/v1/auth/login;x=1")).isTrue();
        assertThat(AuthFilter.isPublic("/api/v1/me;x=/api/v1/meta")).isFalse();
        assertThat(AuthFilter.isPublic(null)).isFalse();
    }
}
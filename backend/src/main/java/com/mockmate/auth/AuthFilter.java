package com.mockmate.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;

import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Deny by default: only the paths listed below can be used without logging in. */
public class AuthFilter extends OncePerRequestFilter {
    public static final String USER_ATTR = "mockmate.user";

    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/logout",
            "/api/v1/meta",
            "/actuator/health");

    private static final String UNAUTHORIZED_JSON =
            "{\"error\":{\"code\":\"unauthorized\",\"message\":\"Please log in to continue.\"}}";

    private final TokenService tokens;

    public AuthFilter(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (isPublic(request.getServletPath())) {
            chain.doFilter(request, response);
            return;
        }
        Optional<AuthenticatedUser> caller = tokens.verify(readCookie(request));
        if (caller.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(UNAUTHORIZED_JSON);
            return;
        }
        request.setAttribute(USER_ATTR, caller.get());
        chain.doFilter(request, response);
    }

    /** Exact match only. Anything unusual (extra slash, odd path) is NOT public. */
    static boolean isPublic(String servletPath) {
        return PUBLIC_PATHS.contains(normalize(servletPath));
    }

    static String normalize(String path) {
        if (path == null) {
            return "";
        }
        int semicolon = path.indexOf(';');
        return semicolon >= 0 ? path.substring(0, semicolon) : path;
    }

    private static String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (SessionCookies.NAME.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}
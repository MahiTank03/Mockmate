package com.mockmate.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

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
    private final Function<UUID, Optional<Integer>> currentVersionOf;

    public AuthFilter(TokenService tokens, Function<UUID, Optional<Integer>> currentVersionOf) {
        this.tokens = tokens;
        this.currentVersionOf = currentVersionOf;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (isPublic(request.getServletPath())) {
            chain.doFilter(request, response);
            return;
        }
        String token = readCookie(request);
        // A deleted account has no version, so its tokens stop working too.
        Optional<AuthenticatedUser> caller = tokens.verify(token)
                .filter(user -> currentVersionOf.apply(user.id())
                        .map(version -> version == tokens.versionOf(token))
                        .orElse(false));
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
package com.mockmate.common;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Browsers add an Origin header to requests that change something. If it names a website we do not know,
 * the request is refused. Requests with no Origin (curl, tests, servers) are not browser attacks, so they pass.
 * Reading data (GET) is never blocked here.
 */
public class OriginCheckFilter extends OncePerRequestFilter implements Ordered {
    private static final Set<String> READ_ONLY = Set.of("GET", "HEAD", "OPTIONS");
    private static final String FORBIDDEN_JSON =
            "{\"error\":{\"code\":\"forbidden_origin\",\"message\":\"This request came from an unexpected website.\"}}";

    private final Set<String> allowed;

    public OriginCheckFilter(Collection<String> allowedOrigins) {
        this.allowed = allowedOrigins.stream()
                .map(OriginCheckFilter::tidy)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String origin = request.getHeader("Origin");
        if (origin != null && !READ_ONLY.contains(request.getMethod()) && !permitted(origin, request)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(FORBIDDEN_JSON);
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean permitted(String origin, HttpServletRequest request) {
        String clean = tidy(origin);
        if (allowed.contains(clean)) {
            return true;
        }
        // Same website as the one serving the API.
        String host = request.getHeader("Host");
        return host != null && clean.equalsIgnoreCase(request.getScheme() + "://" + host);
    }

    private static String tidy(String value) {
        return value.strip().replaceAll("/+$", "");
    }
}
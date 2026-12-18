package com.mockmate.common;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * JSON requests are small here (the longest field is a 2000 character answer), so a large body is refused
 * before it is read. A body with no declared size is refused too. PDF uploads are limited elsewhere.
 */
public class BodySizeFilter extends OncePerRequestFilter implements Ordered {
    private static final Set<String> WITH_BODY = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final String TOO_LARGE_JSON =
            "{\"error\":{\"code\":\"payload_too_large\",\"message\":\"That request is too large.\"}}";

    private final long maxBytes;

    public BodySizeFilter(long maxBytes) {
        this.maxBytes = maxBytes;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 20;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (WITH_BODY.contains(request.getMethod()) && !isUpload(request) && tooBig(request)) {
            response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(TOO_LARGE_JSON);
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean tooBig(HttpServletRequest request) {
        long length = request.getContentLengthLong();
        boolean undeclared = length < 0 && request.getHeader("Transfer-Encoding") != null;
        return length > maxBytes || undeclared;
    }

    private static boolean isUpload(HttpServletRequest request) {
        String type = request.getContentType();
        return type != null && type.toLowerCase(Locale.ROOT).startsWith("multipart/");
    }
}
package com.mockmate.common;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HardeningConfig {
    private static final List<String> LOCAL_DEV =
            List.of("http://localhost:5173", "http://localhost:5174", "http://127.0.0.1:5173");

    @Bean
    public SecurityHeadersFilter securityHeadersFilter() {
        return new SecurityHeadersFilter();
    }

    /**
     * MOCKMATE_SECURITY_ALLOWED_ORIGINS, when set, is the complete list. Otherwise the local development
     * addresses plus ALLOWED_ORIGIN (the live website address) are allowed.
     */
    @Bean
    public OriginCheckFilter originCheckFilter(
            @Value("${mockmate.security.allowed-origins:}") String explicit,
            @Value("${mockmate.allowed-origin:}") String siteOrigin) {
        List<String> origins = new ArrayList<>();
        if (!explicit.isBlank()) {
            origins.addAll(Arrays.asList(explicit.split(",")));
        } else {
            origins.addAll(LOCAL_DEV);
            origins.addAll(Arrays.asList(siteOrigin.split(",")));
        }
        return new OriginCheckFilter(origins);
    }

    @Bean
    public BodySizeFilter bodySizeFilter(@Value("${mockmate.security.max-body-bytes:65536}") long maxBytes) {
        return new BodySizeFilter(maxBytes);
    }
}
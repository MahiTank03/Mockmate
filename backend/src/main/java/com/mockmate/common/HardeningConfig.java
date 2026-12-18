package com.mockmate.common;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class HardeningConfig {
    @Bean
    public SecurityHeadersFilter securityHeadersFilter() {
        return new SecurityHeadersFilter();
    }

    /** At deploy time set MOCKMATE_SECURITY_ALLOWED_ORIGINS to the real website address, for example https://mockmate.example. */
    @Bean
    public OriginCheckFilter originCheckFilter(
            @Value("${mockmate.security.allowed-origins:http://localhost:5173,http://localhost:5174,http://127.0.0.1:5173}")
            String origins) {
        return new OriginCheckFilter(Arrays.asList(origins.split(",")));
    }

    @Bean
    public BodySizeFilter bodySizeFilter(@Value("${mockmate.security.max-body-bytes:65536}") long maxBytes) {
        return new BodySizeFilter(maxBytes);
    }
}
package com.mockmate.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AuthConfig {
    @Bean
    public AuthFilter authFilter(TokenService tokens, UserRepository users) {
        return new AuthFilter(tokens, users::findTokenVersion);
    }
}
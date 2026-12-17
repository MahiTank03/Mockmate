package com.mockmate.auth;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

@Service
public class TokenService {
    private static final String ISSUER = "mockmate";

    private final byte[] secret;
    private final Duration lifetime;
    private final Clock clock;

    public TokenService(@Value("${mockmate.auth.jwt-secret:}") String secret,
                        @Value("${mockmate.auth.token-minutes:60}") long tokenMinutes,
                        Clock clock) {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be set and at least 32 characters long.");
        }
        this.secret = bytes;
        this.lifetime = Duration.ofMinutes(tokenMinutes);
        this.clock = clock;
    }

    /** A token for a user whose password was never changed. */
    public String issue(UUID userId, String role) {
        return issue(userId, role, 0);
    }

    public String issue(UUID userId, String role, int version) {
        Instant now = clock.instant();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .subject(userId.toString())
                .claim("role", role)
                .claim("ver", version)
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(lifetime)))
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secret));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not sign token", e);
        }
    }

    /** The version inside a token that verify() already accepted. Older tokens count as 0. */
    public int versionOf(String token) {
        try {
            Integer version = SignedJWT.parse(token).getJWTClaimsSet().getIntegerClaim("ver");
            return version == null ? 0 : version;
        } catch (ParseException e) {
            return -1;
        }
    }

    /** Returns the caller only if the signature, issuer and expiry are all good. */
    public Optional<AuthenticatedUser> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            if (!jwt.verify(new MACVerifier(secret))) {
                return Optional.empty();
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Date expires = claims.getExpirationTime();
            String role = claims.getStringClaim("role");
            if (!ISSUER.equals(claims.getIssuer()) || claims.getSubject() == null
                    || role == null || expires == null
                    || !expires.toInstant().isAfter(clock.instant())) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedUser(UUID.fromString(claims.getSubject()), role));
        } catch (ParseException | JOSEException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
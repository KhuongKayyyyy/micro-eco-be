package com.example.apiGateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtVerifierTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-0123456789";
    private final JwtVerifier verifier = new JwtVerifier(SECRET);

    private String token(String secret, String type, long ttlMillis) {
        return Jwts.builder()
                .subject("u1")
                .claim("role", "ADMIN")
                .claim("type", type)
                .expiration(new Date(System.currentTimeMillis() + ttlMillis))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
    }

    @Test
    void acceptsValidAccessToken() {
        var user = verifier.verify(token(SECRET, "access", 60_000)).orElseThrow();
        assertEquals("u1", user.userId());
        assertEquals("ADMIN", user.role());
    }

    @Test
    void rejectsRefreshExpiredForgedAndGarbageTokens() {
        assertTrue(verifier.verify(token(SECRET, "refresh", 60_000)).isEmpty());
        assertTrue(verifier.verify(token(SECRET, "access", -60_000)).isEmpty());
        assertTrue(verifier.verify(token("another-secret-another-secret-0123456789", "access", 60_000)).isEmpty());
        assertTrue(verifier.verify("not-a-jwt").isEmpty());
    }
}

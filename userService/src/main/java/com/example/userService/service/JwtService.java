package com.example.userService.service;

import com.example.shared.exception.UnauthorizedException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Issues and parses HS256 JWTs. The api-gateway validates access tokens with the same secret.
 */
@Component
public class JwtService {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_TYPE = "type";
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";
    public static final String ROLE_GUEST = "GUEST";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;
    private final Duration guestTtl;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.access-ttl-minutes:15}") long accessTtlMinutes,
                      @Value("${jwt.refresh-ttl-days:7}") long refreshTtlDays,
                      @Value("${jwt.guest-ttl-days:30}") long guestTtlDays) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("jwt.secret must be at least 32 bytes for HS256");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessTtl = Duration.ofMinutes(accessTtlMinutes);
        this.refreshTtl = Duration.ofDays(refreshTtlDays);
        this.guestTtl = Duration.ofDays(guestTtlDays);
    }

    public String createAccessToken(String userId, String role) {
        return build(userId, role, TYPE_ACCESS, accessTtl, null);
    }

    public String createGuestToken(String guestId) {
        return build(guestId, ROLE_GUEST, TYPE_ACCESS, guestTtl, null);
    }

    public String createRefreshToken(String userId, String role, String tokenId) {
        return build(userId, role, TYPE_REFRESH, refreshTtl, tokenId);
    }

    /** Parses a refresh token; throws {@link UnauthorizedException} if invalid, expired or not a refresh token. */
    public Claims parseRefreshToken(String token) {
        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new UnauthorizedException("Refresh token is invalid");
        }
        if (!TYPE_REFRESH.equals(claims.get(CLAIM_TYPE, String.class)) || claims.getId() == null) {
            throw new UnauthorizedException("Refresh token is invalid");
        }
        return claims;
    }

    public long accessTtlSeconds() {
        return accessTtl.toSeconds();
    }

    public long guestTtlSeconds() {
        return guestTtl.toSeconds();
    }

    public Instant refreshExpiry() {
        return Instant.now().plus(refreshTtl);
    }

    public String newTokenId() {
        return UUID.randomUUID().toString();
    }

    private String build(String subject, String role, String type, Duration ttl, String tokenId) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(subject)
                .claim(CLAIM_ROLE, role)
                .claim(CLAIM_TYPE, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)));
        if (tokenId != null) {
            builder.id(tokenId);
        }
        return builder.signWith(key, Jwts.SIG.HS256).compact();
    }
}

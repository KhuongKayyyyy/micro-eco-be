package com.example.userService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Server-side record of an issued refresh token. The id equals the JWT id (jti); rotation or logout revokes it.
 */
@Document(collection = "refresh_tokens")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefreshTokenRecord {

    @Id
    private String id;

    @Indexed
    private String userId;

    private boolean revoked;

    @Indexed(expireAfter = "0s")
    private Instant expiresAt;

    private Instant createdAt;
}

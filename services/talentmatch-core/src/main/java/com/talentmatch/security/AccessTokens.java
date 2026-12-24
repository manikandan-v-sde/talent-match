package com.talentmatch.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

public final class AccessTokens {

    private AccessTokens() {
    }

    public record Access(UUID userId, String email, String name, String role, String tokenId, Instant expiresAt) {
    }

    public static String issue(String secret, UUID userId, String email, String name, String role, String tokenId, Instant issuedAt, Instant expiresAt) {
        return Jwts.builder()
                .id(tokenId)
                .subject(userId.toString())
                .claim("email", email)
                .claim("name", name)
                .claim("role", role)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(key(secret))
                .compact();
    }

    public static Access parse(String secret, String token) {
        Claims claims = Jwts.parser().verifyWith(key(secret)).build().parseSignedClaims(token).getPayload();
        String name = claims.get("name", String.class);
        return new Access(
                UUID.fromString(claims.getSubject()),
                claims.get("email", String.class),
                name == null ? "" : name,
                claims.get("role", String.class),
                claims.getId(),
                claims.getExpiration().toInstant()
        );
    }

    public static SecretKey key(String secret) {
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");
        }
        return Keys.hmacShaKeyFor(bytes);
    }
}

package com.talentmatch.auth;

import com.talentmatch.configuration.TalentMatchProperties;
import com.talentmatch.user.Role;
import com.talentmatch.user.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {

    private final TalentMatchProperties properties;
    private final SecretKey key;

    public JwtService(TalentMatchProperties properties) {
        this.properties = properties;
        byte[] bytes = properties.jwt().secret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String accessToken(User user, String tokenId, Instant issuedAt) {
        Instant expires = issuedAt.plus(properties.jwt().accessTtl());
        return Jwts.builder()
                .id(tokenId)
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expires))
                .signWith(key)
                .compact();
    }

    public Optional<AccessToken> parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            AccessToken access = new AccessToken(
                    UUID.fromString(claims.getSubject()),
                    claims.get("email", String.class),
                    Role.valueOf(claims.get("role", String.class)),
                    claims.getId(),
                    claims.getExpiration().toInstant()
            );
            return Optional.of(access);
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }

    public long accessTtlSeconds() {
        return properties.jwt().accessTtl().toSeconds();
    }

    public record AccessToken(UUID userId, String email, Role role, String tokenId, Instant expiresAt) {
    }
}

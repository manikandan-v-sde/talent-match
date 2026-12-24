package com.talentmatch.auth;

import com.talentmatch.security.AccessTokens;
import com.talentmatch.security.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private final AccountRepository accounts;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redis;
    private final String jwtSecret;
    private final Duration accessTtl;
    private final Duration refreshTtl;
    private final SecureRandom random = new SecureRandom();

    public AuthService(AccountRepository accounts, RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
                       StringRedisTemplate redis,
                       @Value("${talentmatch.jwt-secret}") String jwtSecret,
                       @Value("${talentmatch.access-ttl}") Duration accessTtl,
                       @Value("${talentmatch.refresh-ttl}") Duration refreshTtl) {
        this.accounts = accounts;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.redis = redis;
        this.jwtSecret = jwtSecret;
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
        AccessTokens.key(jwtSecret);
    }

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        if (accounts.existsByEmailIgnoreCase(request.email())) {
            throw ApiException.conflict("An account with that email already exists");
        }
        Account account = accounts.save(Account.register(request.email(), passwordEncoder.encode(request.password()), request.fullName()));
        return issue(account);
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        Account account = accounts.findByEmailIgnoreCase(request.email())
                .filter(Account::isEnabled)
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password");
        }
        return issue(account);
    }

    @Transactional
    public TokenResponse refresh(String rawRefreshToken) {
        RefreshTokenRow stored = refreshTokens.findByTokenHash(sha256(rawRefreshToken))
                .orElseThrow(() -> ApiException.unauthorized("Refresh token is invalid"));
        Account account = accounts.findById(stored.getUserId())
                .filter(Account::isEnabled)
                .orElseThrow(() -> ApiException.unauthorized("Refresh token is invalid"));
        if (stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("Refresh token is invalid");
        }
        stored.revoke();
        return issue(account);
    }

    @Transactional
    public void logout(String rawRefreshToken, String accessToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokens.findByTokenHash(sha256(rawRefreshToken)).ifPresent(RefreshTokenRow::revoke);
        }
        if (accessToken != null && accessToken.regionMatches(true, 0, "Bearer ", 0, 7)) {
            try {
                AccessTokens.Access access = AccessTokens.parse(jwtSecret, accessToken.substring(7).trim());
                Duration ttl = Duration.between(Instant.now(), access.expiresAt());
                if (!ttl.isNegative() && !ttl.isZero()) {
                    redis.opsForValue().set("denylist:" + access.tokenId(), "1", ttl);
                }
            } catch (RuntimeException ex) {
                throw ApiException.unauthorized("Authentication is required");
            }
        }
    }

    public UserResponse me() {
        AccessTokens.Access access = com.talentmatch.security.CurrentAccess.requireUser();
        Account account = accounts.findById(access.userId()).orElseThrow(() -> ApiException.unauthorized("Authentication is required"));
        return new UserResponse(account.getId(), account.getEmail(), account.getFullName(), account.getRole());
    }

    private TokenResponse issue(Account account) {
        String refresh = newRefresh(account.getId());
        Instant now = Instant.now();
        String access = AccessTokens.issue(jwtSecret, account.getId(), account.getEmail(), account.getFullName(), account.getRole(), UUID.randomUUID().toString(), now, now.plus(accessTtl));
        return new TokenResponse(access, refresh, "Bearer", accessTtl.toSeconds());
    }

    private String newRefresh(UUID userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(RefreshTokenRow.issue(userId, sha256(raw), Instant.now().plus(refreshTtl)));
        return raw;
    }

    static String sha256(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    public record RegisterRequest(
            @jakarta.validation.constraints.Email @jakarta.validation.constraints.NotBlank String email,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min = 8, max = 72) String password,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 200) String fullName
    ) {}

    public record LoginRequest(
            @jakarta.validation.constraints.Email @jakarta.validation.constraints.NotBlank String email,
            @jakarta.validation.constraints.NotBlank String password
    ) {}

    public record RefreshRequest(@jakarta.validation.constraints.NotBlank String refreshToken) {}

    public record LogoutRequest(String refreshToken) {}

    public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresInSeconds) {}

    public record UserResponse(UUID id, String email, String fullName, String role) {}
}

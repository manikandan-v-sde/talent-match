package com.talentmatch.auth;

import com.talentmatch.security.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AccountRepository accounts;
    @Mock
    private RefreshTokenRepository refreshTokens;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> values;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(
                accounts,
                refreshTokens,
                passwordEncoder,
                redis,
                "0123456789abcdef0123456789abcdef",
                Duration.ofMinutes(15),
                Duration.ofDays(7)
        );
    }

    @Test
    void registerCreatesAccountAndReturnsTokens() {
        AuthService.RegisterRequest request =
                new AuthService.RegisterRequest("new@example.com", "password123", "New User");

        when(accounts.existsByEmailIgnoreCase(request.email())).thenReturn(false);
        when(passwordEncoder.encode(request.password())).thenReturn("encoded");
        when(accounts.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(refreshTokens.save(any(RefreshTokenRow.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthService.TokenResponse response = service.register(request);

        assertEquals("Bearer", response.tokenType());
        assertEquals(900, response.expiresInSeconds());
        verify(accounts).save(any(Account.class));
        verify(refreshTokens).save(any(RefreshTokenRow.class));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        AuthService.RegisterRequest request =
                new AuthService.RegisterRequest("used@example.com", "password123", "Used User");
        when(accounts.existsByEmailIgnoreCase(request.email())).thenReturn(true);

        ApiException exception = assertThrows(ApiException.class, () -> service.register(request));

        assertEquals(409, exception.status());
    }

    @Test
    void loginRejectsWrongPassword() {
        Account account = Account.register("login@example.com", "encoded", "Login User");
        when(accounts.findByEmailIgnoreCase("login@example.com")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("wrong-password", "encoded")).thenReturn(false);

        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.login(new AuthService.LoginRequest("login@example.com", "wrong-password"))
        );

        assertEquals(401, exception.status());
    }

    @Test
    void refreshRejectsExpiredToken() {
        RefreshTokenRow stored = RefreshTokenRow.issue(UUID.randomUUID(), AuthService.sha256("expired"), Instant.now().minusSeconds(60));
        when(refreshTokens.findByTokenHash(AuthService.sha256("expired"))).thenReturn(Optional.of(stored));

        ApiException exception = assertThrows(
                ApiException.class,
                () -> service.refresh("expired")
        );

        assertEquals(401, exception.status());
    }

    @Test
    void logoutDenylistsCurrentAccessToken() {
        String secret = "0123456789abcdef0123456789abcdef";
        Account account = Account.register("logout@example.com", "encoded", "Logout User");
        String access = com.talentmatch.security.AccessTokens.issue(
                secret,
                account.getId(),
                account.getEmail(),
                account.getFullName(),
                account.getRole(),
                UUID.randomUUID().toString(),
                Instant.now(),
                Instant.now().plusSeconds(900)
        );
        when(redis.opsForValue()).thenReturn(values);

        service.logout(null, "Bearer " + access);

        verify(values).set(anyString(), anyString(), any(Duration.class));
    }
}

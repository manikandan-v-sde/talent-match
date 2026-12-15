package com.talentmatch.auth;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateProfileRepository;
import com.talentmatch.common.exception.ApiException;
import com.talentmatch.common.security.Digests;
import com.talentmatch.configuration.TalentMatchProperties;
import com.talentmatch.preferences.JobPreference;
import com.talentmatch.preferences.JobPreferenceRepository;
import com.talentmatch.user.Role;
import com.talentmatch.user.User;
import com.talentmatch.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final CandidateProfileRepository profiles;
    private final JobPreferenceRepository preferences;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AccessTokenDenylist denylist;
    private final TalentMatchProperties properties;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository users, CandidateProfileRepository profiles, JobPreferenceRepository preferences,
                       RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder, JwtService jwtService,
                       AccessTokenDenylist denylist, TalentMatchProperties properties) {
        this.users = users;
        this.profiles = profiles;
        this.preferences = preferences;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.denylist = denylist;
        this.properties = properties;
    }

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        if (users.existsByEmailIgnoreCase(request.email())) {
            throw ApiException.conflict("An account with that email already exists");
        }
        User user = users.save(User.register(request.email(), passwordEncoder.encode(request.password()), request.fullName()));
        CandidateProfile profile = profiles.save(CandidateProfile.forUser(user));
        preferences.save(JobPreference.forCandidate(profile));
        return issue(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        User user = users.findByEmailIgnoreCase(request.email())
                .filter(User::isEnabled)
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password");
        }
        return issue(user);
    }

    @Transactional
    public TokenResponse refresh(String rawRefreshToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(Digests.sha256(rawRefreshToken))
                .orElseThrow(() -> ApiException.unauthorized("Refresh token is invalid"));
        if (stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now()) || !stored.getUser().isEnabled()) {
            throw ApiException.unauthorized("Refresh token is invalid");
        }
        stored.revoke();
        return issue(stored.getUser());
    }

    @Transactional
    public void logout(String rawRefreshToken, String accessToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokens.findByTokenHash(Digests.sha256(rawRefreshToken)).ifPresent(RefreshToken::revoke);
        }
        if (accessToken != null && accessToken.startsWith("Bearer ")) {
            jwtService.parse(accessToken.substring(7).trim()).ifPresent(token -> denylist.deny(token.tokenId(), token.expiresAt()));
        }
    }

    @Transactional
    public UserResponse updateName(User user, String fullName) {
        user.setFullName(fullName);
        return UserResponse.from(user);
    }

    private TokenResponse issue(User user) {
        String refresh = newRefreshToken(user);
        String access = jwtService.accessToken(user, UUID.randomUUID().toString(), Instant.now());
        return new TokenResponse(access, refresh, "Bearer", jwtService.accessTtlSeconds());
    }

    private String newRefreshToken(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expires = Instant.now().plus(properties.jwt().refreshTtl());
        refreshTokens.save(RefreshToken.issue(user, Digests.sha256(raw), expires));
        return raw;
    }

    public record RegisterRequest(
            @jakarta.validation.constraints.Email @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 255) String email,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(min = 8, max = 72) String password,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 200) String fullName
    ) {
    }

    public record LoginRequest(
            @jakarta.validation.constraints.Email @jakarta.validation.constraints.NotBlank String email,
            @jakarta.validation.constraints.NotBlank String password
    ) {
    }

    public record RefreshRequest(@jakarta.validation.constraints.NotBlank String refreshToken) {
    }

    public record LogoutRequest(String refreshToken) {
    }

    public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresInSeconds) {
    }

    public record UserResponse(UUID id, String email, String fullName, Role role) {
        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
        }
    }
}

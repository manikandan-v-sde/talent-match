package com.talentmatch.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
class Account {
    @Id
    private UUID id;
    @Column(nullable = false, unique = true)
    private String email;
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;
    @Column(name = "full_name", nullable = false)
    private String fullName;
    @Column(nullable = false, length = 20)
    private String role;
    @Column(nullable = false)
    private boolean enabled;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    static Account register(String email, String passwordHash, String fullName) {
        Account account = new Account();
        account.id = UUID.randomUUID();
        account.email = email.toLowerCase().trim();
        account.passwordHash = passwordHash;
        account.fullName = fullName.trim();
        account.role = "USER";
        account.enabled = true;
        Instant now = Instant.now();
        account.createdAt = now;
        account.updatedAt = now;
        return account;
    }

    UUID getId() { return id; }
    String getEmail() { return email; }
    String getPasswordHash() { return passwordHash; }
    String getFullName() { return fullName; }
    String getRole() { return role; }
    boolean isEnabled() { return enabled; }
    void setFullName(String fullName) { this.fullName = fullName; this.updatedAt = Instant.now(); }
}

interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}

@Entity
@Table(name = "refresh_tokens")
class RefreshTokenRow {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(nullable = false)
    private boolean revoked;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    static RefreshTokenRow issue(UUID userId, String tokenHash, Instant expiresAt) {
        RefreshTokenRow row = new RefreshTokenRow();
        row.id = UUID.randomUUID();
        row.userId = userId;
        row.tokenHash = tokenHash;
        row.expiresAt = expiresAt;
        row.revoked = false;
        row.createdAt = Instant.now();
        return row;
    }

    UUID getUserId() { return userId; }
    Instant getExpiresAt() { return expiresAt; }
    boolean isRevoked() { return revoked; }
    void revoke() { this.revoked = true; }
}

interface RefreshTokenRepository extends JpaRepository<RefreshTokenRow, UUID> {
    Optional<RefreshTokenRow> findByTokenHash(String tokenHash);
}

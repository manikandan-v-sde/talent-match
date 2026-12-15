package com.talentmatch.auth;

import com.talentmatch.user.Role;

import java.util.UUID;

public record AuthPrincipal(UUID userId, String email, Role role) {
}

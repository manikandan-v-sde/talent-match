package com.talentmatch.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentAccess {

    private CurrentAccess() {
    }

    public static AccessTokens.Access requireUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AccessTokens.Access access)) {
            throw ApiException.unauthorized("Authentication is required");
        }
        return access;
    }

    public static boolean isService() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream().anyMatch(authority -> "ROLE_SERVICE".equals(authority.getAuthority()));
    }
}

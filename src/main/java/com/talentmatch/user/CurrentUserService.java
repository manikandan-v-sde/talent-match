package com.talentmatch.user;

import com.talentmatch.auth.AuthPrincipal;
import com.talentmatch.common.exception.ApiException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    private final UserRepository users;

    public CurrentUserService(UserRepository users) {
        this.users = users;
    }

    public User requireUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw ApiException.unauthorized("Authentication is required");
        }
        return users.findById(principal.userId())
                .filter(User::isEnabled)
                .orElseThrow(() -> ApiException.unauthorized("Authentication is required"));
    }
}

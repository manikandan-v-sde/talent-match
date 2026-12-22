package com.talentmatch.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/api/auth/register")
    public AuthService.TokenResponse register(@Valid @RequestBody AuthService.RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping("/api/auth/login")
    public AuthService.TokenResponse login(@Valid @RequestBody AuthService.LoginRequest request) {
        return auth.login(request);
    }

    @PostMapping("/api/auth/refresh")
    public AuthService.TokenResponse refresh(@Valid @RequestBody AuthService.RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/api/auth/logout")
    public void logout(@RequestBody(required = false) AuthService.LogoutRequest request,
                       @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        auth.logout(request == null ? null : request.refreshToken(), authorization);
    }

    @GetMapping("/api/users/me")
    public AuthService.UserResponse me() {
        return auth.me();
    }
}

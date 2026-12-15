package com.talentmatch.auth;

import com.talentmatch.user.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final AuthService auth;
    private final CurrentUserService currentUser;

    public AuthController(AuthService auth, CurrentUserService currentUser) {
        this.auth = auth;
        this.currentUser = currentUser;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthService.TokenResponse register(@Valid @RequestBody AuthService.RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping("/auth/login")
    public AuthService.TokenResponse login(@Valid @RequestBody AuthService.LoginRequest request) {
        return auth.login(request);
    }

    @PostMapping("/auth/refresh")
    public AuthService.TokenResponse refresh(@Valid @RequestBody AuthService.RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) AuthService.LogoutRequest request,
                       @RequestHeader(value = "Authorization", required = false) String authorization) {
        auth.logout(request == null ? null : request.refreshToken(), authorization);
    }

    @GetMapping("/users/me")
    public AuthService.UserResponse me() {
        return AuthService.UserResponse.from(currentUser.requireUser());
    }

    @PutMapping("/users/me")
    public AuthService.UserResponse updateMe(@Valid @RequestBody NameRequest request) {
        return auth.updateName(currentUser.requireUser(), request.fullName());
    }

    public record NameRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 200) String fullName) {
    }
}

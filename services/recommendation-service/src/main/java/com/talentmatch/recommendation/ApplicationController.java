package com.talentmatch.recommendation;

import com.talentmatch.security.AccessTokens;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final RecommendationLifecycleService lifecycle;

    public ApplicationController(RecommendationLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecommendationLifecycleService.ApplicationResponse apply(
            @AuthenticationPrincipal AccessTokens.Access access,
            @Valid @RequestBody RecommendationLifecycleService.ApplyRequest request) {
        return lifecycle.apply(access.userId(), request.jobId(), request.notes());
    }

    @PatchMapping("/{id}")
    public RecommendationLifecycleService.ApplicationResponse update(
            @AuthenticationPrincipal AccessTokens.Access access,
            @PathVariable UUID id,
            @Valid @RequestBody RecommendationLifecycleService.UpdateApplicationRequest request) {
        return lifecycle.updateApplication(access.userId(), id, request.status(), request.notes());
    }

    @GetMapping
    public List<RecommendationLifecycleService.ApplicationResponse> history(
            @AuthenticationPrincipal AccessTokens.Access access) {
        return lifecycle.applications(access.userId());
    }
}

package com.talentmatch.recommendation;

import com.talentmatch.security.AccessTokens;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/saved-jobs")
public class SavedJobController {

    private final RecommendationLifecycleService lifecycle;

    public SavedJobController(RecommendationLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RecommendationLifecycleService.SavedJobResponse save(
            @AuthenticationPrincipal AccessTokens.Access access,
            @Valid @RequestBody RecommendationLifecycleService.SaveJobRequest request) {
        return lifecycle.saveJob(access.userId(), request.jobId());
    }

    @GetMapping
    public List<RecommendationLifecycleService.SavedJobResponse> list(
            @AuthenticationPrincipal AccessTokens.Access access) {
        return lifecycle.savedJobs(access.userId());
    }

    @DeleteMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal AccessTokens.Access access, @PathVariable UUID jobId) {
        lifecycle.removeSavedJob(access.userId(), jobId);
    }
}

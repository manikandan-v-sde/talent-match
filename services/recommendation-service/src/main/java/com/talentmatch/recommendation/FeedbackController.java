package com.talentmatch.recommendation;

import com.talentmatch.security.AccessTokens;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    private final RecommendationLifecycleService lifecycle;

    public FeedbackController(RecommendationLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submit(@AuthenticationPrincipal AccessTokens.Access access,
                       @Valid @RequestBody RecommendationLifecycleService.FeedbackRequest request) {
        lifecycle.submitFeedback(access.userId(), request.jobId(), request.type(), request.comment());
    }

    @PostMapping("/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dismiss(@AuthenticationPrincipal AccessTokens.Access access,
                       @Valid @RequestBody RecommendationLifecycleService.DismissRequest request) {
        lifecycle.submitFeedback(access.userId(), request.jobId(), FeedbackType.DISMISS, request.comment());
    }
}

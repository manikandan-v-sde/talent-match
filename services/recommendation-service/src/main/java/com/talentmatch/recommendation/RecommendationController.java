package com.talentmatch.recommendation;

import jakarta.validation.Valid;
import com.talentmatch.security.AccessTokens;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendations;

    public RecommendationController(RecommendationService recommendations) {
        this.recommendations = recommendations;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<RecommendationService.RecommendationResponse> recommend(
            @AuthenticationPrincipal AccessTokens.Access access,
            @Valid @RequestBody RecommendationService.RecommendationRequest request
    ) {
        return recommendations.recommend(access.userId(), request);
    }

    @GetMapping
    public List<RecommendationService.RecommendationResponse> list(
            @AuthenticationPrincipal AccessTokens.Access access
    ) {
        return recommendations.list(access.userId());
    }

    @GetMapping("/{id}")
    public RecommendationService.RecommendationResponse get(
            @AuthenticationPrincipal AccessTokens.Access access,
            @PathVariable java.util.UUID id
    ) {
        return recommendations.get(access.userId(), id);
    }
}

package com.talentmatch.recommendation;

import com.talentmatch.common.api.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendations;

    public RecommendationController(RecommendationService recommendations) {
        this.recommendations = recommendations;
    }

    @PostMapping
    public List<RecommendationService.RecommendationResponse> generate() {
        return recommendations.generate();
    }

    @PostMapping("/refresh")
    public List<RecommendationService.RecommendationResponse> refresh() {
        return recommendations.generate();
    }

    @GetMapping
    public PageResponse<RecommendationService.RecommendationResponse> list(@RequestParam(defaultValue = "0") int page,
                                                                           @RequestParam(defaultValue = "20") int size) {
        return recommendations.list(page, size);
    }

    @GetMapping("/{id}")
    public RecommendationService.RecommendationResponse get(@PathVariable UUID id) {
        return recommendations.get(id);
    }
}

package com.talentmatch.recommendation;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Component
public class RecommendationInvalidator {

    private final RecommendationRepository recommendations;

    public RecommendationInvalidator(RecommendationRepository recommendations) {
        this.recommendations = recommendations;
    }

    @Transactional
    public void invalidate(UUID candidateId) {
        recommendations.deleteByCandidateId(candidateId);
    }
}

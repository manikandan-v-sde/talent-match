package com.talentmatch.feedback;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RecommendationFeedbackRepository extends JpaRepository<RecommendationFeedback, UUID> {

    List<RecommendationFeedback> findByCandidateId(UUID candidateId);

    long countByCandidateId(UUID candidateId);
}

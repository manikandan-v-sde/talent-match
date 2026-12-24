package com.talentmatch.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecommendationRepository extends JpaRepository<RecommendationRecord, UUID> {

    List<RecommendationRecord> findAllByUserIdOrderByScoreDesc(UUID userId);

    Optional<RecommendationRecord> findByIdAndUserId(UUID id, UUID userId);

    void deleteAllByUserId(UUID userId);

    void deleteByUserIdAndJobId(UUID userId, UUID jobId);
}

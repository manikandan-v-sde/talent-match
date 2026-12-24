package com.talentmatch.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FeedbackRepository extends JpaRepository<FeedbackRecord, UUID> {

    List<FeedbackRecord> findAllByUserId(UUID userId);
}

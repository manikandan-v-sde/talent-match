package com.talentmatch.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavedJobRepository extends JpaRepository<SavedJobRecord, UUID> {

    List<SavedJobRecord> findAllByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<SavedJobRecord> findByUserIdAndJobId(UUID userId, UUID jobId);

    void deleteByUserIdAndJobId(UUID userId, UUID jobId);
}

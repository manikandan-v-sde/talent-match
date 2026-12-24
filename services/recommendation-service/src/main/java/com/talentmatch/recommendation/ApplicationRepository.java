package com.talentmatch.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository extends JpaRepository<ApplicationRecord, UUID> {

    List<ApplicationRecord> findAllByUserIdOrderByAppliedAtDesc(UUID userId);

    Optional<ApplicationRecord> findByIdAndUserId(UUID id, UUID userId);

    Optional<ApplicationRecord> findByUserIdAndJobId(UUID userId, UUID jobId);
}

package com.talentmatch.resume;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface ResumeRepository extends JpaRepository<ResumeEntity, UUID> {
    Optional<ResumeEntity> findByIdAndUserId(UUID id, UUID userId);
    Optional<ResumeEntity> findFirstByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, String status);
}

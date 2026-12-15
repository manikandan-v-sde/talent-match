package com.talentmatch.candidate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CandidateCertificationRepository extends JpaRepository<CandidateCertification, UUID> {
    List<CandidateCertification> findByCandidateId(UUID candidateId);
}

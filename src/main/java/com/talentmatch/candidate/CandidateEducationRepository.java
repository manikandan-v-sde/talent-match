package com.talentmatch.candidate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CandidateEducationRepository extends JpaRepository<CandidateEducation, UUID> {

    List<CandidateEducation> findByCandidateId(UUID candidateId);

    Optional<CandidateEducation> findByIdAndCandidateId(UUID id, UUID candidateId);
}

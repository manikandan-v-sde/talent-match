package com.talentmatch.candidate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CandidateExperienceRepository extends JpaRepository<CandidateExperience, UUID> {

    List<CandidateExperience> findByCandidateIdOrderByStartDateDesc(UUID candidateId);

    Optional<CandidateExperience> findByIdAndCandidateId(UUID id, UUID candidateId);
}

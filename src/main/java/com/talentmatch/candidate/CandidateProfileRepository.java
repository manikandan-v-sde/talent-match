package com.talentmatch.candidate;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CandidateProfileRepository extends JpaRepository<CandidateProfile, UUID> {

    @EntityGraph(attributePaths = "user")
    Optional<CandidateProfile> findByUserId(UUID userId);

    @EntityGraph(attributePaths = {"user", "skills", "skills.skill"})
    Optional<CandidateProfile> findWithSkillsByUserId(UUID userId);

    @EntityGraph(attributePaths = {"user", "skills", "skills.skill"})
    Optional<CandidateProfile> findDetailedById(UUID id);
}

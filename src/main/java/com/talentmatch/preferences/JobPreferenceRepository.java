package com.talentmatch.preferences;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JobPreferenceRepository extends JpaRepository<JobPreference, UUID> {

    @EntityGraph(attributePaths = "candidate")
    Optional<JobPreference> findByCandidateId(UUID candidateId);

    Optional<JobPreference> findDetailedByCandidateId(UUID candidateId);
}

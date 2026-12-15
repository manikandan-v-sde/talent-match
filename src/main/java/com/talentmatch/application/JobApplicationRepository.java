package com.talentmatch.application;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobApplicationRepository extends JpaRepository<JobApplication, UUID> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"job", "job.company"})
    List<JobApplication> findByCandidateIdOrderByAppliedAtDesc(UUID candidateId);

    Optional<JobApplication> findByIdAndCandidateId(UUID id, UUID candidateId);

    Optional<JobApplication> findByCandidateIdAndJobId(UUID candidateId, UUID jobId);
}

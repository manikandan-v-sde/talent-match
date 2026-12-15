package com.talentmatch.savedjob;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavedJobRepository extends JpaRepository<SavedJob, UUID> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"job", "job.company"})
    List<SavedJob> findByCandidateIdOrderByCreatedAtDesc(UUID candidateId);

    Optional<SavedJob> findByCandidateIdAndJobId(UUID candidateId, UUID jobId);

    void deleteByCandidateIdAndJobId(UUID candidateId, UUID jobId);
}

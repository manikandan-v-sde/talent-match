package com.talentmatch.resume;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResumeRepository extends JpaRepository<Resume, UUID> {

    Optional<Resume> findByIdAndCandidateId(UUID id, UUID candidateId);

    List<Resume> findByCandidateIdAndStatusNotOrderByCreatedAtDesc(UUID candidateId, ResumeStatus excluded);

    List<Resume> findByCandidateIdAndStatusIn(UUID candidateId, List<ResumeStatus> statuses);
}

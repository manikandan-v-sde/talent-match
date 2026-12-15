package com.talentmatch.recommendation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RecommendationRepository extends JpaRepository<Recommendation, UUID> {

    @Query("""
            select r from Recommendation r
            join fetch r.job j
            left join fetch j.company
            where r.candidate.id = :candidateId
            """)
    java.util.List<Recommendation> findAllForCandidate(@Param("candidateId") UUID candidateId);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"job", "job.company"})
    Page<Recommendation> findByCandidateIdOrderByScoreDescRequiredCoverageDesc(UUID candidateId, Pageable pageable);

    Optional<Recommendation> findByIdAndCandidateId(UUID id, UUID candidateId);

    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query("delete from Recommendation r where r.candidate.id = :candidateId")
    void deleteByCandidateId(@Param("candidateId") UUID candidateId);
}

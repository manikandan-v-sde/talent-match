package com.talentmatch.job;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    Optional<Job> findBySourceCodeAndExternalId(String sourceCode, String externalId);

    Optional<Job> findByNormalizedUrl(String normalizedUrl);

    Optional<Job> findByContentHash(String contentHash);

    @Query("""
            select j from Job j
            left join j.company c
            where j.status = com.talentmatch.job.JobStatus.ACTIVE
              and (j.expiresAt is null or j.expiresAt > :now)
              and (
                    :query = ''
                    or lower(j.title) like lower(concat('%', :query, '%'))
                    or lower(coalesce(j.description, '')) like lower(concat('%', :query, '%'))
                    or lower(coalesce(c.name, '')) like lower(concat('%', :query, '%'))
                  )
              and (
                    :location = ''
                    or lower(coalesce(j.location, '')) like lower(concat('%', :location, '%'))
                  )
            """)
    Page<Job> search(@Param("query") String query, @Param("location") String location, @Param("now") Instant now, Pageable pageable);

    @EntityGraph(attributePaths = {"company", "skills", "skills.skill"})
    @Query("""
            select distinct j from Job j
            where j.status = com.talentmatch.job.JobStatus.ACTIVE
              and (j.expiresAt is null or j.expiresAt > :now)
            """)
    List<Job> findActiveWithDetails(@Param("now") Instant now);

    @EntityGraph(attributePaths = {"company", "skills", "skills.skill"})
    Optional<Job> findWithDetailsById(UUID id);

    List<Job> findBySourceCodeAndStatus(String sourceCode, JobStatus status);

    @Query("select j.externalId from Job j where j.sourceCode = :sourceCode")
    List<String> findExternalIdsBySourceCode(@Param("sourceCode") String sourceCode);

    Optional<Job> findByContentHashAndIdNot(String contentHash, UUID id);

    List<Job> findByContentHashAndSourceCodeNot(String contentHash, String sourceCode);

    @EntityGraph(attributePaths = {"company", "skills", "skills.skill"})
    List<Job> findByIdIn(Collection<UUID> ids);

    @Query("""
            select j.id from Job j
            where j.status = com.talentmatch.job.JobStatus.ACTIVE
              and (j.expiresAt is null or j.expiresAt > :now)
            """)
    List<UUID> findActiveIds(@Param("now") Instant now);

    long countBySourceCode(String sourceCode);
}

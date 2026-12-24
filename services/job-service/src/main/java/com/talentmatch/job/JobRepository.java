package com.talentmatch.job;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

interface JobRepository extends JpaRepository<JobEntity, UUID> {
    Optional<JobEntity> findBySourceCodeAndExternalId(String sourceCode, String externalId);
    Optional<JobEntity> findByNormalizedUrl(String normalizedUrl);
    Optional<JobEntity> findFirstByContentHashOrderByCreatedAtAsc(String contentHash);
    List<JobEntity> findAllBySourceCodeAndStatus(String sourceCode, String status);

    @Query("""
            select j from JobEntity j
            where j.status = 'ACTIVE'
              and (:query = '' or lower(j.title) like lower(concat('%', :query, '%')))
              and (:location = '' or lower(j.location) like lower(concat('%', :location, '%')))
            order by j.postedAt desc nulls last, j.title asc
            """)
    Page<JobEntity> search(@Param("query") String query,
                           @Param("location") String location,
                           Pageable pageable);
}

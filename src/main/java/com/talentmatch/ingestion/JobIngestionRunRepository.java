package com.talentmatch.ingestion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JobIngestionRunRepository extends JpaRepository<JobIngestionRun, UUID> {
    Page<JobIngestionRun> findAllByOrderByStartedAtDesc(Pageable pageable);
}

package com.talentmatch.ingestion;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogStateRepository extends JpaRepository<CatalogState, Short> {
}

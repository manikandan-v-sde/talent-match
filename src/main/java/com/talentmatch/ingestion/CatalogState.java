package com.talentmatch.ingestion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "catalog_state")
public class CatalogState {

    @Id
    private Short id;

    @Column(nullable = false)
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CatalogState() {
    }

    public long getVersion() {
        return version;
    }

    public void bump() {
        this.version++;
        this.updatedAt = Instant.now();
    }
}

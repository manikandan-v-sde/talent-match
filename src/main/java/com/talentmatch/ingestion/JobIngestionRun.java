package com.talentmatch.ingestion;

import com.talentmatch.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "job_ingestion_runs")
public class JobIngestionRun extends BaseEntity {

    @Column(name = "source_code", nullable = false, length = 40)
    private String sourceCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IngestionStatus status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "fetched_count", nullable = false)
    private int fetchedCount;

    @Column(name = "inserted_count", nullable = false)
    private int insertedCount;

    @Column(name = "updated_count", nullable = false)
    private int updatedCount;

    @Column(name = "duplicate_count", nullable = false)
    private int duplicateCount;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    protected JobIngestionRun() {
    }

    public static JobIngestionRun start(String sourceCode) {
        JobIngestionRun run = new JobIngestionRun();
        run.sourceCode = sourceCode;
        run.status = IngestionStatus.RUNNING;
        run.startedAt = Instant.now();
        return run;
    }

    public void succeed(int fetched, int inserted, int updated, int duplicates) {
        this.status = IngestionStatus.SUCCEEDED;
        this.finishedAt = Instant.now();
        this.fetchedCount = fetched;
        this.insertedCount = inserted;
        this.updatedCount = updated;
        this.duplicateCount = duplicates;
        this.errorMessage = null;
    }

    public void fail(String message) {
        this.status = IngestionStatus.FAILED;
        this.finishedAt = Instant.now();
        this.errorMessage = message == null ? "Ingestion failed" : message.substring(0, Math.min(message.length(), 500));
    }

    public String getSourceCode() {
        return sourceCode;
    }

    public IngestionStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public int getFetchedCount() {
        return fetchedCount;
    }

    public int getInsertedCount() {
        return insertedCount;
    }

    public int getUpdatedCount() {
        return updatedCount;
    }

    public int getDuplicateCount() {
        return duplicateCount;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}

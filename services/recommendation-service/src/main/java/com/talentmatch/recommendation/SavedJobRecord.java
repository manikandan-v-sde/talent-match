package com.talentmatch.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "saved_jobs")
public class SavedJobRecord {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "job_json", nullable = false, columnDefinition = "text")
    private String jobJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SavedJobRecord() {
    }

    public static SavedJobRecord create(UUID userId, JobCatalogClient.JobItem job, String jobJson, Instant createdAt) {
        SavedJobRecord record = new SavedJobRecord();
        record.id = UUID.randomUUID();
        record.userId = userId;
        record.jobId = job.id();
        record.jobJson = jobJson;
        record.createdAt = createdAt;
        return record;
    }

    public UUID getId() {
        return id;
    }

    public UUID getJobId() {
        return jobId;
    }

    public String getJobJson() {
        return jobJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

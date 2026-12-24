package com.talentmatch.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "job_applications")
public class ApplicationRecord {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "job_json", nullable = false, columnDefinition = "text")
    private String jobJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status;

    @Column(length = 2000)
    private String notes;

    @Column(name = "applied_at", nullable = false)
    private Instant appliedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ApplicationRecord() {
    }

    public static ApplicationRecord applied(UUID userId, JobCatalogClient.JobItem job, String jobJson,
                                            String notes, Instant now) {
        ApplicationRecord record = new ApplicationRecord();
        record.id = UUID.randomUUID();
        record.userId = userId;
        record.jobId = job.id();
        record.jobJson = jobJson;
        record.status = ApplicationStatus.APPLIED;
        record.notes = notes;
        record.appliedAt = now;
        record.updatedAt = now;
        return record;
    }

    public void update(ApplicationStatus status, String notes) {
        if (status != null) {
            this.status = status;
        }
        if (notes != null) {
            this.notes = notes;
        }
    }

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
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

    public ApplicationStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getAppliedAt() {
        return appliedAt;
    }
}

package com.talentmatch.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recommendation_feedback")
public class FeedbackRecord {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "job_title", nullable = false, length = 500)
    private String jobTitle;

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_type", nullable = false, length = 30)
    private FeedbackType type;

    @Column(length = 1000)
    private String comment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FeedbackRecord() {
    }

    public static FeedbackRecord create(UUID userId, UUID jobId, String jobTitle,
                                        FeedbackType type, String comment, Instant createdAt) {
        FeedbackRecord record = new FeedbackRecord();
        record.id = UUID.randomUUID();
        record.userId = userId;
        record.jobId = jobId;
        record.jobTitle = jobTitle;
        record.type = type;
        record.comment = comment;
        record.createdAt = createdAt;
        return record;
    }

    public UUID getJobId() {
        return jobId;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public FeedbackType getType() {
        return type;
    }
}

package com.talentmatch.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recommendations")
public class RecommendationRecord {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(nullable = false)
    private double score;

    @Column(name = "response_json", nullable = false, columnDefinition = "text")
    private String responseJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RecommendationRecord() {
    }

    public static RecommendationRecord create(UUID id, UUID userId, UUID jobId, double score,
                                              String responseJson, Instant createdAt) {
        RecommendationRecord record = new RecommendationRecord();
        record.id = id;
        record.userId = userId;
        record.jobId = jobId;
        record.score = score;
        record.responseJson = responseJson;
        record.createdAt = createdAt;
        return record;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getJobId() {
        return jobId;
    }

    public double getScore() {
        return score;
    }

    public String getResponseJson() {
        return responseJson;
    }
}

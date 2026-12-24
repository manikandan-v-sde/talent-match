package com.talentmatch.resume;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resumes")
class ResumeEntity {

    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;
    @Column(name = "content_type", nullable = false, length = 120)
    private String contentType;
    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;
    @Column(nullable = false, length = 20)
    private String status;
    @Column(name = "parsed_json", columnDefinition = "TEXT")
    private String parsedJson;
    @Column(name = "error_message", length = 500)
    private String errorMessage;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    static ResumeEntity pending(UUID userId, String filename, String contentType, long sizeBytes) {
        ResumeEntity resume = new ResumeEntity();
        resume.id = UUID.randomUUID();
        resume.userId = userId;
        resume.originalFilename = filename;
        resume.contentType = contentType;
        resume.sizeBytes = sizeBytes;
        resume.status = "PENDING";
        Instant now = Instant.now();
        resume.createdAt = now;
        resume.updatedAt = now;
        return resume;
    }

    void complete(String parsedJson) {
        status = "COMPLETED";
        this.parsedJson = parsedJson;
        errorMessage = null;
        updatedAt = Instant.now();
    }

    void fail(String message) {
        status = "FAILED";
        errorMessage = message;
        updatedAt = Instant.now();
    }

    UUID getId() {
        return id;
    }

    UUID getUserId() {
        return userId;
    }

    String getOriginalFilename() {
        return originalFilename;
    }

    String getContentType() {
        return contentType;
    }

    long getSizeBytes() {
        return sizeBytes;
    }

    String getStatus() {
        return status;
    }

    String getParsedJson() {
        return parsedJson;
    }

    String getErrorMessage() {
        return errorMessage;
    }
}

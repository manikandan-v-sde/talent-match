package com.talentmatch.job;

import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "jobs")
class JobEntity {

    @Id
    private UUID id;
    @Column(name = "source_code", nullable = false, length = 40)
    private String sourceCode;
    @Column(name = "external_id", nullable = false, length = 200)
    private String externalId;
    @Column(nullable = false, length = 300)
    private String title;
    @Column(length = 200)
    private String company;
    @Column(columnDefinition = "TEXT")
    private String description;
    @Column(length = 300)
    private String location;
    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type")
    private EmploymentType employmentType;
    @Enumerated(EnumType.STRING)
    @Column(name = "experience_level")
    private ExperienceLevel experienceLevel;
    @Column(name = "min_years")
    private Double minYears;
    @Column(name = "max_years")
    private Double maxYears;
    @Column(name = "salary_min")
    private Integer salaryMin;
    @Column(name = "salary_max")
    private Integer salaryMax;
    @Column(name = "salary_currency", length = 3)
    private String salaryCurrency;
    @Enumerated(EnumType.STRING)
    @Column(name = "remote_status", nullable = false)
    private RemoteStatus remoteStatus;
    @Column(name = "posted_at")
    private Instant postedAt;
    @Column(name = "expires_at")
    private Instant expiresAt;
    @Column(name = "application_url", length = 1000)
    private String applicationUrl;
    @Column(name = "normalized_url", length = 1000)
    private String normalizedUrl;
    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;
    @Column(name = "required_skills_json", columnDefinition = "TEXT")
    private String requiredSkillsJson;
    @Column(name = "preferred_skills_json", columnDefinition = "TEXT")
    private String preferredSkillsJson;
    @Column(nullable = false, length = 20)
    private String status;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    static JobEntity create() {
        JobEntity job = new JobEntity();
        job.id = UUID.randomUUID();
        Instant now = Instant.now();
        job.createdAt = now;
        job.updatedAt = now;
        job.status = "ACTIVE";
        job.remoteStatus = RemoteStatus.UNKNOWN;
        return job;
    }

    void touch(String sourceCode, RawJob raw, String normalizedUrl, String contentHash,
               String requiredSkillsJson, String preferredSkillsJson) {
        this.sourceCode = sourceCode;
        externalId = raw.externalId();
        title = raw.title();
        company = raw.company();
        description = raw.description();
        location = raw.location();
        employmentType = raw.employmentType();
        experienceLevel = raw.experienceLevel();
        minYears = raw.minYears();
        maxYears = raw.maxYears();
        salaryMin = raw.salaryMin();
        salaryMax = raw.salaryMax();
        salaryCurrency = raw.currency();
        remoteStatus = raw.remoteStatus() == null ? RemoteStatus.UNKNOWN : raw.remoteStatus();
        postedAt = raw.postedAt();
        expiresAt = raw.expiresAt();
        applicationUrl = raw.applicationUrl();
        normalizedUrl = normalizedUrl;
        this.contentHash = contentHash;
        this.requiredSkillsJson = requiredSkillsJson;
        this.preferredSkillsJson = preferredSkillsJson;
        status = raw.expiresAt() != null && raw.expiresAt().isBefore(Instant.now()) ? "EXPIRED" : "ACTIVE";
        updatedAt = Instant.now();
    }

    void expire() {
        status = "EXPIRED";
        updatedAt = Instant.now();
    }

    UUID getId() { return id; }
    String getSourceCode() { return sourceCode; }
    String getExternalId() { return externalId; }
    String getTitle() { return title; }
    String getCompany() { return company; }
    String getDescription() { return description; }
    String getLocation() { return location; }
    EmploymentType getEmploymentType() { return employmentType; }
    ExperienceLevel getExperienceLevel() { return experienceLevel; }
    Double getMinYears() { return minYears; }
    Double getMaxYears() { return maxYears; }
    Integer getSalaryMin() { return salaryMin; }
    Integer getSalaryMax() { return salaryMax; }
    String getSalaryCurrency() { return salaryCurrency; }
    RemoteStatus getRemoteStatus() { return remoteStatus; }
    Instant getPostedAt() { return postedAt; }
    Instant getExpiresAt() { return expiresAt; }
    String getApplicationUrl() { return applicationUrl; }
    String getNormalizedUrl() { return normalizedUrl; }
    String getContentHash() { return contentHash; }
    String getRequiredSkillsJson() { return requiredSkillsJson; }
    String getPreferredSkillsJson() { return preferredSkillsJson; }
    String getStatus() { return status; }
}

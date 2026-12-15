package com.talentmatch.recommendation;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.common.persistence.BaseEntity;
import com.talentmatch.job.Job;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "recommendations")
public class Recommendation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private CandidateProfile candidate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    private Job job;

    @Column(nullable = false)
    private double score;

    @Column(name = "required_coverage", nullable = false)
    private double requiredCoverage;

    @Column(name = "breakdown_json", nullable = false, columnDefinition = "text")
    private String breakdownJson;

    @Column(nullable = false, columnDefinition = "text")
    private String explanation;

    @Column(name = "profile_version", nullable = false)
    private long profileVersion;

    @Column(name = "preference_version", nullable = false)
    private long preferenceVersion;

    @Column(name = "catalog_version", nullable = false)
    private long catalogVersion;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    protected Recommendation() {
    }

    public static Recommendation create(CandidateProfile candidate, Job job, double score, double requiredCoverage,
                                        String breakdownJson, String explanation, long profileVersion,
                                        long preferenceVersion, long catalogVersion) {
        Recommendation row = new Recommendation();
        row.candidate = candidate;
        row.job = job;
        row.score = score;
        row.requiredCoverage = requiredCoverage;
        row.breakdownJson = breakdownJson;
        row.explanation = explanation;
        row.profileVersion = profileVersion;
        row.preferenceVersion = preferenceVersion;
        row.catalogVersion = catalogVersion;
        row.generatedAt = Instant.now();
        return row;
    }

    public CandidateProfile getCandidate() {
        return candidate;
    }

    public Job getJob() {
        return job;
    }

    public double getScore() {
        return score;
    }

    public double getRequiredCoverage() {
        return requiredCoverage;
    }

    public String getBreakdownJson() {
        return breakdownJson;
    }

    public String getExplanation() {
        return explanation;
    }

    public long getProfileVersion() {
        return profileVersion;
    }

    public long getPreferenceVersion() {
        return preferenceVersion;
    }

    public long getCatalogVersion() {
        return catalogVersion;
    }

    public Instant getGeneratedAt() {
        return generatedAt;
    }
}

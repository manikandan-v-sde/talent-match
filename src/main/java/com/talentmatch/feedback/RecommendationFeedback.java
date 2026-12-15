package com.talentmatch.feedback;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.common.persistence.BaseEntity;
import com.talentmatch.job.Job;
import com.talentmatch.recommendation.Recommendation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "recommendation_feedback")
public class RecommendationFeedback extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private CandidateProfile candidate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    private Job job;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recommendation_id")
    private Recommendation recommendation;

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_type", nullable = false, length = 30)
    private FeedbackType feedbackType;

    @Column(length = 1000)
    private String comment;

    protected RecommendationFeedback() {
    }

    public static RecommendationFeedback of(CandidateProfile candidate, Job job, Recommendation recommendation, FeedbackType type, String comment) {
        RecommendationFeedback row = new RecommendationFeedback();
        row.candidate = candidate;
        row.job = job;
        row.recommendation = recommendation;
        row.feedbackType = type;
        row.comment = comment;
        return row;
    }

    public Job getJob() {
        return job;
    }

    public FeedbackType getFeedbackType() {
        return feedbackType;
    }

    public String getComment() {
        return comment;
    }

    public CandidateProfile getCandidate() {
        return candidate;
    }
}

package com.talentmatch.feedback;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateService;
import com.talentmatch.common.exception.ApiException;
import com.talentmatch.job.Job;
import com.talentmatch.job.JobRepository;
import com.talentmatch.recommendation.RecommendationInvalidator;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class FeedbackService {

    private final RecommendationFeedbackRepository feedback;
    private final JobRepository jobs;
    private final CandidateService candidates;
    private final RecommendationInvalidator invalidator;

    public FeedbackService(RecommendationFeedbackRepository feedback, JobRepository jobs,
                           CandidateService candidates, RecommendationInvalidator invalidator) {
        this.feedback = feedback;
        this.jobs = jobs;
        this.candidates = candidates;
        this.invalidator = invalidator;
    }

    @Transactional
    public void submit(UUID jobId, FeedbackType type, String comment) {
        CandidateProfile profile = candidates.requireProfile();
        Job job = jobs.findById(jobId).orElseThrow(() -> ApiException.notFound("Job was not found"));
        feedback.save(RecommendationFeedback.of(profile, job, null, type, comment));
        invalidator.invalidate(profile.getId());
    }

    public record FeedbackRequest(@NotNull UUID jobId, @NotNull FeedbackType type, @Size(max = 1000) String comment) {
    }

    public record DismissRequest(@NotNull UUID jobId, @Size(max = 1000) String comment) {
    }
}

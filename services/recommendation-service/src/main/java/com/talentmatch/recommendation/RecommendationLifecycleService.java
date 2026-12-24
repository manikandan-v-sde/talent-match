package com.talentmatch.recommendation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.security.ApiException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class RecommendationLifecycleService {

    private final JobCatalogClient jobCatalog;
    private final FeedbackRepository feedback;
    private final RecommendationRepository recommendations;
    private final SavedJobRepository savedJobs;
    private final ApplicationRepository applications;
    private final ObjectMapper objectMapper;

    public RecommendationLifecycleService(JobCatalogClient jobCatalog, FeedbackRepository feedback,
                                          RecommendationRepository recommendations, SavedJobRepository savedJobs,
                                          ApplicationRepository applications, ObjectMapper objectMapper) {
        this.jobCatalog = jobCatalog;
        this.feedback = feedback;
        this.recommendations = recommendations;
        this.savedJobs = savedJobs;
        this.applications = applications;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void submitFeedback(UUID userId, UUID jobId, FeedbackType type, String comment) {
        JobCatalogClient.JobItem job = jobCatalog.getJob(jobId);
        feedback.save(FeedbackRecord.create(userId, jobId, job.title(), type, comment, Instant.now()));
        if (type == FeedbackType.DISMISS) {
            recommendations.deleteByUserIdAndJobId(userId, jobId);
        }
    }

    @Transactional
    public SavedJobResponse saveJob(UUID userId, UUID jobId) {
        if (savedJobs.findByUserIdAndJobId(userId, jobId).isPresent()) {
            throw ApiException.conflict("Job is already saved");
        }
        JobCatalogClient.JobItem job = jobCatalog.getJob(jobId);
        SavedJobRecord record = savedJobs.save(SavedJobRecord.create(
                userId, job, write(job), Instant.now()));
        return new SavedJobResponse(record.getId(), record.getCreatedAt(), job);
    }

    @Transactional(readOnly = true)
    public List<SavedJobResponse> savedJobs(UUID userId) {
        return savedJobs.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(record -> new SavedJobResponse(
                        record.getId(), record.getCreatedAt(), readJob(record.getJobJson())))
                .toList();
    }

    @Transactional
    public void removeSavedJob(UUID userId, UUID jobId) {
        if (savedJobs.findByUserIdAndJobId(userId, jobId).isEmpty()) {
            throw ApiException.notFound("Saved job was not found");
        }
        savedJobs.deleteByUserIdAndJobId(userId, jobId);
    }

    @Transactional
    public ApplicationResponse apply(UUID userId, UUID jobId, String notes) {
        if (applications.findByUserIdAndJobId(userId, jobId).isPresent()) {
            throw ApiException.conflict("An application for this job already exists");
        }
        JobCatalogClient.JobItem job = jobCatalog.getJob(jobId);
        ApplicationRecord record = applications.save(ApplicationRecord.applied(
                userId, job, write(job), notes, Instant.now()));
        return applicationResponse(record);
    }

    @Transactional
    public ApplicationResponse updateApplication(UUID userId, UUID id, ApplicationStatus status, String notes) {
        ApplicationRecord record = applications.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ApiException.notFound("Application was not found"));
        record.update(status, notes);
        return applicationResponse(record);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> applications(UUID userId) {
        return applications.findAllByUserIdOrderByAppliedAtDesc(userId).stream()
                .map(this::applicationResponse)
                .toList();
    }

    private ApplicationResponse applicationResponse(ApplicationRecord record) {
        return new ApplicationResponse(record.getId(), record.getStatus(), record.getNotes(),
                record.getAppliedAt(), readJob(record.getJobJson()));
    }

    private String write(JobCatalogClient.JobItem job) {
        try {
            return objectMapper.writeValueAsString(job);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Job details could not be stored", ex);
        }
    }

    private JobCatalogClient.JobItem readJob(String json) {
        try {
            return objectMapper.readValue(json, JobCatalogClient.JobItem.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored job details could not be read", ex);
        }
    }

    public record FeedbackRequest(@NotNull UUID jobId, @NotNull FeedbackType type,
                                  @Size(max = 1000) String comment) {
    }

    public record DismissRequest(@NotNull UUID jobId, @Size(max = 1000) String comment) {
    }

    public record SaveJobRequest(@NotNull UUID jobId) {
    }

    public record SavedJobResponse(UUID id, Instant savedAt, JobCatalogClient.JobItem job) {
    }

    public record ApplyRequest(@NotNull UUID jobId, @Size(max = 2000) String notes) {
    }

    public record UpdateApplicationRequest(ApplicationStatus status, @Size(max = 2000) String notes) {
    }

    public record ApplicationResponse(UUID id, ApplicationStatus status, String notes,
                                      Instant appliedAt, JobCatalogClient.JobItem job) {
    }
}

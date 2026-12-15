package com.talentmatch.application;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateService;
import com.talentmatch.common.exception.ApiException;
import com.talentmatch.job.Job;
import com.talentmatch.job.JobRepository;
import com.talentmatch.job.JobResponse;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ApplicationService {

    private final JobApplicationRepository applications;
    private final JobRepository jobs;
    private final CandidateService candidates;

    public ApplicationService(JobApplicationRepository applications, JobRepository jobs, CandidateService candidates) {
        this.applications = applications;
        this.jobs = jobs;
        this.candidates = candidates;
    }

    @Transactional
    public ApplicationResponse markApplied(UUID jobId, String notes) {
        CandidateProfile profile = candidates.requireProfile();
        if (applications.findByCandidateIdAndJobId(profile.getId(), jobId).isPresent()) {
            throw ApiException.conflict("An application for this job already exists");
        }
        Job job = jobs.findWithDetailsById(jobId).orElseThrow(() -> ApiException.notFound("Job was not found"));
        JobApplication application = applications.save(JobApplication.applied(profile, job, notes));
        return ApplicationResponse.from(application);
    }

    @Transactional
    public ApplicationResponse update(UUID id, ApplicationStatus status, String notes) {
        CandidateProfile profile = candidates.requireProfile();
        JobApplication application = applications.findByIdAndCandidateId(id, profile.getId())
                .orElseThrow(() -> ApiException.notFound("Application was not found"));
        if (status != null) {
            application.setStatus(status);
        }
        if (notes != null) {
            application.setNotes(notes);
        }
        return ApplicationResponse.from(application);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> history() {
        CandidateProfile profile = candidates.requireProfile();
        return applications.findByCandidateIdOrderByAppliedAtDesc(profile.getId()).stream().map(ApplicationResponse::from).toList();
    }

    public record ApplyRequest(@NotNull UUID jobId, @Size(max = 2000) String notes) {
    }

    public record UpdateApplicationRequest(ApplicationStatus status, @Size(max = 2000) String notes) {
    }

    public record ApplicationResponse(UUID id, ApplicationStatus status, String notes, Instant appliedAt, JobResponse job) {
        static ApplicationResponse from(JobApplication application) {
            return new ApplicationResponse(application.getId(), application.getStatus(), application.getNotes(), application.getAppliedAt(), JobResponse.summary(application.getJob()));
        }
    }
}

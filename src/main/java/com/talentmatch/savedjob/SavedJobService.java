package com.talentmatch.savedjob;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateService;
import com.talentmatch.common.exception.ApiException;
import com.talentmatch.job.Job;
import com.talentmatch.job.JobRepository;
import com.talentmatch.job.JobResponse;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SavedJobService {

    private final SavedJobRepository savedJobs;
    private final JobRepository jobs;
    private final CandidateService candidates;

    public SavedJobService(SavedJobRepository savedJobs, JobRepository jobs, CandidateService candidates) {
        this.savedJobs = savedJobs;
        this.jobs = jobs;
        this.candidates = candidates;
    }

    @Transactional
    public SavedJobResponse save(UUID jobId) {
        CandidateProfile profile = candidates.requireProfile();
        if (savedJobs.findByCandidateIdAndJobId(profile.getId(), jobId).isPresent()) {
            throw ApiException.conflict("Job is already saved");
        }
        Job job = jobs.findWithDetailsById(jobId).orElseThrow(() -> ApiException.notFound("Job was not found"));
        SavedJob saved = savedJobs.save(SavedJob.of(profile, job));
        return SavedJobResponse.from(saved);
    }

    @Transactional
    public void remove(UUID jobId) {
        CandidateProfile profile = candidates.requireProfile();
        if (savedJobs.findByCandidateIdAndJobId(profile.getId(), jobId).isEmpty()) {
            throw ApiException.notFound("Saved job was not found");
        }
        savedJobs.deleteByCandidateIdAndJobId(profile.getId(), jobId);
    }

    @Transactional(readOnly = true)
    public List<SavedJobResponse> list() {
        CandidateProfile profile = candidates.requireProfile();
        return savedJobs.findByCandidateIdOrderByCreatedAtDesc(profile.getId()).stream().map(SavedJobResponse::from).toList();
    }

    public record SaveJobRequest(@NotNull UUID jobId) {
    }

    public record SavedJobResponse(UUID id, Instant savedAt, JobResponse job) {
        static SavedJobResponse from(SavedJob saved) {
            return new SavedJobResponse(saved.getId(), saved.getCreatedAt(), JobResponse.summary(saved.getJob()));
        }
    }
}

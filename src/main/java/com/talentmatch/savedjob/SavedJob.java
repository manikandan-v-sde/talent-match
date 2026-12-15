package com.talentmatch.savedjob;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.common.persistence.BaseEntity;
import com.talentmatch.job.Job;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "saved_jobs")
public class SavedJob extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private CandidateProfile candidate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    private Job job;

    protected SavedJob() {
    }

    public static SavedJob of(CandidateProfile candidate, Job job) {
        SavedJob row = new SavedJob();
        row.candidate = candidate;
        row.job = job;
        return row;
    }

    public Job getJob() {
        return job;
    }

    public CandidateProfile getCandidate() {
        return candidate;
    }
}

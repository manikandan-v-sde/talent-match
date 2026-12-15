package com.talentmatch.job;

import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record JobResponse(
        UUID id,
        String source,
        String title,
        String company,
        String location,
        EmploymentType employmentType,
        ExperienceLevel experienceLevel,
        Double minYears,
        Double maxYears,
        Integer salaryMin,
        Integer salaryMax,
        String salaryCurrency,
        RemoteStatus remoteStatus,
        Instant postedAt,
        Instant expiresAt,
        String applicationUrl,
        JobStatus status,
        String description,
        List<String> requiredSkills,
        List<String> preferredSkills
) {
    public static JobResponse summary(Job job) {
        return of(job, false);
    }

    public static JobResponse detail(Job job) {
        return of(job, true);
    }

    private static JobResponse of(Job job, boolean includeDescription) {
        return new JobResponse(
                job.getId(),
                job.getSourceCode(),
                job.getTitle(),
                job.getCompany() == null ? null : job.getCompany().getName(),
                job.getLocation(),
                job.getEmploymentType(),
                job.getExperienceLevel(),
                job.getMinYears(),
                job.getMaxYears(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                job.getSalaryCurrency(),
                job.getRemoteStatus(),
                job.getPostedAt(),
                job.getExpiresAt(),
                job.getApplicationUrl(),
                job.getStatus(),
                includeDescription ? job.getDescription() : null,
                job.getSkills().stream().filter(JobSkill::isRequired).map(skill -> skill.getSkill().getDisplayName()).sorted().toList(),
                job.getSkills().stream().filter(skill -> !skill.isRequired()).map(skill -> skill.getSkill().getDisplayName()).sorted().toList()
        );
    }
}

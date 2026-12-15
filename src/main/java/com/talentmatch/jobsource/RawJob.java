package com.talentmatch.jobsource;

import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;

import java.time.Instant;
import java.util.List;

public record RawJob(
        String externalId,
        String title,
        String company,
        String description,
        List<String> requiredSkills,
        List<String> preferredSkills,
        String location,
        EmploymentType employmentType,
        ExperienceLevel experienceLevel,
        Double minYears,
        Double maxYears,
        Integer salaryMin,
        Integer salaryMax,
        String currency,
        RemoteStatus remoteStatus,
        Instant postedAt,
        Instant expiresAt,
        String applicationUrl
) {
}

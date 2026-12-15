package com.talentmatch.recommendation;

import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.preferences.WorkMode;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class MatchInput {

    private MatchInput() {
    }

    public record LocationView(String city, String region, String country, boolean remoteOk) {
    }

    public record CandidateView(
            Set<String> skills,
            Map<String, String> skillLabels,
            Double years,
            String currentTitle,
            List<String> historyTitles,
            ExperienceLevel experienceLevel,
            List<String> preferredTitles,
            Set<String> preferredSkills,
            List<LocationView> locations,
            Set<EmploymentType> employmentTypes,
            Set<WorkMode> workModes,
            Integer salaryMin,
            Integer salaryMax,
            Set<String> excludedCompanies,
            Map<String, Integer> relevantTitles,
            Map<String, Integer> notRelevantTitles
    ) {
    }

    public record JobView(
            String id,
            String title,
            String companyKey,
            String companyName,
            String location,
            RemoteStatus remoteStatus,
            EmploymentType employmentType,
            ExperienceLevel experienceLevel,
            Double minYears,
            Double maxYears,
            Integer salaryMin,
            Integer salaryMax,
            Set<String> requiredSkills,
            Set<String> preferredSkills,
            Map<String, String> skillLabels,
            boolean expired,
            Instant postedAt
    ) {
    }
}

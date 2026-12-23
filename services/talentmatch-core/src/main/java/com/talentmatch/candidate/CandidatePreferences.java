package com.talentmatch.candidate;

import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.preferences.WorkMode;

import java.util.List;
import java.util.Set;

public record CandidatePreferences(
        List<String> preferredSkills,
        List<String> preferredTitles,
        ExperienceLevel experienceLevel,
        List<CandidateLocation> locations,
        Set<EmploymentType> employmentTypes,
        Set<WorkMode> workModes,
        Integer salaryMin,
        Integer salaryMax,
        List<String> excludedCompanies
) {
    public CandidatePreferences {
        preferredSkills = preferredSkills == null ? List.of() : List.copyOf(preferredSkills);
        preferredTitles = preferredTitles == null ? List.of() : List.copyOf(preferredTitles);
        locations = locations == null ? List.of() : List.copyOf(locations);
        employmentTypes = employmentTypes == null ? Set.of() : Set.copyOf(employmentTypes);
        workModes = workModes == null ? Set.of() : Set.copyOf(workModes);
        excludedCompanies = excludedCompanies == null ? List.of() : List.copyOf(excludedCompanies);
    }

    public static CandidatePreferences empty() {
        return new CandidatePreferences(List.of(), List.of(), null, List.of(), Set.of(), Set.of(), null, null, List.of());
    }
}

package com.talentmatch.candidate;

import java.util.List;

public record CandidateProfile(
        List<String> skills,
        Double yearsOfExperience,
        String currentTitle,
        List<String> historyTitles
) {
    public CandidateProfile {
        skills = skills == null ? List.of() : List.copyOf(skills);
        historyTitles = historyTitles == null ? List.of() : List.copyOf(historyTitles);
    }

    public static CandidateProfile empty() {
        return new CandidateProfile(List.of(), null, null, List.of());
    }
}

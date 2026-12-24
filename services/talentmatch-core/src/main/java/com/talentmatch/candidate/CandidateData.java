package com.talentmatch.candidate;

public record CandidateData(CandidateProfile profile, CandidatePreferences preferences, boolean profileConfirmed) {
    public CandidateData {
        profile = profile == null ? CandidateProfile.empty() : profile;
        preferences = preferences == null ? CandidatePreferences.empty() : preferences;
    }

    public static CandidateData empty() {
        return new CandidateData(CandidateProfile.empty(), CandidatePreferences.empty(), false);
    }
}

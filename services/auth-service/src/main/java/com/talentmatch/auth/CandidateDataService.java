package com.talentmatch.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.candidate.CandidateData;
import com.talentmatch.candidate.CandidatePreferences;
import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.security.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
class CandidateDataService {

    private final CandidateDataRepository candidates;
    private final ObjectMapper objectMapper;

    CandidateDataService(CandidateDataRepository candidates, ObjectMapper objectMapper) {
        this.candidates = candidates;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    CandidateProfile profile(UUID userId) {
        return data(userId).profile();
    }

    @Transactional
    CandidateProfile updateProfile(UUID userId, CandidateProfile profile) {
        if (profile.yearsOfExperience() != null
                && (profile.yearsOfExperience() < 0 || profile.yearsOfExperience() > 80)) {
            throw ApiException.badRequest("Years of experience must be between 0 and 80");
        }
        CandidateData updated = new CandidateData(profile, data(userId).preferences(), true);
        save(userId, updated);
        return updated.profile();
    }

    @Transactional(readOnly = true)
    CandidatePreferences preferences(UUID userId) {
        return data(userId).preferences();
    }

    @Transactional
    CandidatePreferences updatePreferences(UUID userId, CandidatePreferences preferences) {
        if (preferences.salaryMin() != null && preferences.salaryMin() < 0
                || preferences.salaryMax() != null && preferences.salaryMax() < 0
                || preferences.salaryMin() != null && preferences.salaryMax() != null
                && preferences.salaryMin() > preferences.salaryMax()) {
            throw ApiException.badRequest("Salary range is invalid");
        }
        CandidateData existing = data(userId);
        CandidateData updated = new CandidateData(existing.profile(), preferences, existing.profileConfirmed());
        save(userId, updated);
        return updated.preferences();
    }

    @Transactional(readOnly = true)
    CandidateData data(UUID userId) {
        return candidates.findById(userId)
                .map(row -> row.toData(objectMapper))
                .orElseGet(CandidateData::empty);
    }

    private void save(UUID userId, CandidateData data) {
        CandidateDataRow row = candidates.findById(userId)
                .orElseGet(() -> CandidateDataRow.create(userId, CandidateData.empty(), objectMapper));
        row.setData(data, objectMapper);
        candidates.save(row);
    }
}

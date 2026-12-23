package com.talentmatch.auth;

import com.talentmatch.candidate.CandidateData;
import com.talentmatch.candidate.CandidateLocation;
import com.talentmatch.candidate.CandidatePreferences;
import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.preferences.WorkMode;
import com.talentmatch.security.AccessTokens;
import com.talentmatch.security.ApiException;
import com.talentmatch.security.CurrentAccess;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
class CandidateController {

    private final CandidateDataService candidates;

    CandidateController(CandidateDataService candidates) {
        this.candidates = candidates;
    }

    @GetMapping("/api/candidate/profile")
    CandidateProfile profile(@AuthenticationPrincipal AccessTokens.Access access) {
        return candidates.profile(access.userId());
    }

    @PutMapping("/api/candidate/profile")
    CandidateProfile updateProfile(@AuthenticationPrincipal AccessTokens.Access access,
                                   @Valid @RequestBody ProfileRequest request) {
        return candidates.updateProfile(access.userId(), new CandidateProfile(
                request.skills(), request.yearsOfExperience(), request.currentTitle(), request.historyTitles()
        ));
    }

    @GetMapping("/api/candidate/preferences")
    CandidatePreferences preferences(@AuthenticationPrincipal AccessTokens.Access access) {
        return candidates.preferences(access.userId());
    }

    @PutMapping("/api/candidate/preferences")
    CandidatePreferences updatePreferences(@AuthenticationPrincipal AccessTokens.Access access,
                                           @Valid @RequestBody PreferencesRequest request) {
        List<CandidateLocation> locations = request.locations().stream()
                .map(location -> new CandidateLocation(location.city(), location.region(), location.country(), location.remoteOk()))
                .toList();
        return candidates.updatePreferences(access.userId(), new CandidatePreferences(
                request.preferredSkills(), request.preferredTitles(), request.experienceLevel(), locations,
                request.employmentTypes(), request.workModes(), request.salaryMin(), request.salaryMax(),
                request.excludedCompanies()
        ));
    }

    @GetMapping("/internal/users/{userId}/candidate-data")
    CandidateData internalData(@PathVariable UUID userId) {
        if (!CurrentAccess.isService()) {
            throw ApiException.forbidden("Service authentication is required");
        }
        return candidates.data(userId);
    }

    record ProfileRequest(
            @Size(max = 100) List<@NotBlank @Size(max = 100) String> skills,
            @DecimalMin("0.0") @DecimalMax("80.0") Double yearsOfExperience,
            @Size(max = 200) String currentTitle,
            @Size(max = 50) List<@NotBlank @Size(max = 200) String> historyTitles
    ) {
        ProfileRequest {
            skills = skills == null ? List.of() : skills;
            historyTitles = historyTitles == null ? List.of() : historyTitles;
        }
    }

    record PreferencesRequest(
            @Size(max = 100) List<@NotBlank @Size(max = 100) String> preferredSkills,
            @Size(max = 50) List<@NotBlank @Size(max = 200) String> preferredTitles,
            ExperienceLevel experienceLevel,
            @Size(max = 50) List<@NotNull @Valid LocationRequest> locations,
            Set<EmploymentType> employmentTypes,
            Set<WorkMode> workModes,
            @Min(0) Integer salaryMin,
            @Min(0) Integer salaryMax,
            @Size(max = 100) List<@NotBlank @Size(max = 200) String> excludedCompanies
    ) {
        PreferencesRequest {
            preferredSkills = preferredSkills == null ? List.of() : preferredSkills;
            preferredTitles = preferredTitles == null ? List.of() : preferredTitles;
            locations = locations == null ? List.of() : locations;
            employmentTypes = employmentTypes == null ? Set.of() : employmentTypes;
            workModes = workModes == null ? Set.of() : workModes;
            excludedCompanies = excludedCompanies == null ? List.of() : excludedCompanies;
        }
    }

    record LocationRequest(
            @Size(max = 120) String city,
            @Size(max = 120) String region,
            @Size(max = 120) String country,
            boolean remoteOk
    ) {
    }
}

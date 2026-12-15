package com.talentmatch.preferences;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateService;
import com.talentmatch.common.exception.ApiException;
import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.common.text.TitleDictionary;
import com.talentmatch.recommendation.RecommendationInvalidator;
import com.talentmatch.resume.SkillDictionary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class PreferenceService {

    private final JobPreferenceRepository preferences;
    private final CandidateService candidates;
    private final RecommendationInvalidator invalidator;

    public PreferenceService(JobPreferenceRepository preferences, CandidateService candidates, RecommendationInvalidator invalidator) {
        this.preferences = preferences;
        this.candidates = candidates;
        this.invalidator = invalidator;
    }

    @Transactional(readOnly = true)
    public PreferenceResponse get() {
        return PreferenceResponse.from(load());
    }

    @Transactional
    public PreferenceResponse replace(PreferenceRequest request) {
        if (request.salaryMin() != null && request.salaryMax() != null && request.salaryMin() > request.salaryMax()) {
            throw ApiException.badRequest("salaryMin cannot exceed salaryMax");
        }
        JobPreference preference = load();
        preference.setExperienceLevel(request.experienceLevel());
        preference.setEmploymentTypes(join(request.employmentTypes()));
        preference.setWorkModes(join(request.workModes()));
        preference.setSalaryMin(request.salaryMin());
        preference.setSalaryMax(request.salaryMax());
        preference.setCurrency(request.currency() == null ? "USD" : request.currency().trim().toUpperCase());
        replaceLocations(preference, request.locations());
        replaceTitles(preference, request.titles());
        replaceSkills(preference, request.skills());
        replaceExcluded(preference, request.excludedCompanies());
        touch(preference);
        return PreferenceResponse.from(preference);
    }

    @Transactional
    public PreferenceResponse replaceLocations(List<LocationRequest> locations) {
        JobPreference preference = load();
        replaceLocations(preference, locations);
        touch(preference);
        return PreferenceResponse.from(preference);
    }

    @Transactional
    public PreferenceResponse replaceTitles(List<String> titles) {
        JobPreference preference = load();
        replaceTitles(preference, titles);
        touch(preference);
        return PreferenceResponse.from(preference);
    }

    @Transactional
    public PreferenceResponse replaceSkills(List<String> skills) {
        JobPreference preference = load();
        replaceSkills(preference, skills);
        touch(preference);
        return PreferenceResponse.from(preference);
    }

    private JobPreference load() {
        CandidateProfile profile = candidates.requireProfile();
        return preferences.findDetailedByCandidateId(profile.getId())
                .orElseThrow(() -> ApiException.notFound("Job preferences were not found"));
    }

    private void replaceLocations(JobPreference preference, List<LocationRequest> locations) {
        preference.getLocations().clear();
        if (locations == null) {
            return;
        }
        for (LocationRequest location : locations) {
            preference.getLocations().add(PreferredLocation.of(preference,
                    TextNormalizer.blankToNull(location.city()),
                    TextNormalizer.blankToNull(location.region()),
                    TextNormalizer.blankToNull(location.country()),
                    location.remoteOk()));
        }
    }

    private void replaceTitles(JobPreference preference, List<String> titles) {
        preference.getTitles().clear();
        if (titles == null) {
            return;
        }
        for (String title : titles) {
            if (title == null || title.isBlank()) {
                continue;
            }
            preference.getTitles().add(PreferredJobTitle.of(preference, TextNormalizer.clip(title.trim(), 200),
                    TextNormalizer.clip(TitleDictionary.canonical(title), 200)));
        }
    }

    private void replaceSkills(JobPreference preference, List<String> skills) {
        preference.getPreferredSkills().clear();
        if (skills == null) {
            return;
        }
        Set<String> seen = new java.util.HashSet<>();
        for (String skill : skills) {
            if (skill == null || skill.isBlank()) {
                continue;
            }
            var known = SkillDictionary.normalize(skill);
            String key = known.map(item -> item.normalizedName()).orElseGet(() -> TextNormalizer.skillKey(skill));
            if (key.isBlank() || !seen.add(key)) {
                continue;
            }
            String display = known.map(item -> item.displayName()).orElseGet(() -> TextNormalizer.clip(skill.trim(), 120));
            preference.getPreferredSkills().add(PreferredSkill.of(preference, display, TextNormalizer.clip(key, 120)));
        }
    }

    private void replaceExcluded(JobPreference preference, List<String> companies) {
        preference.getExcludedCompanies().clear();
        if (companies == null) {
            return;
        }
        for (String company : companies) {
            if (company == null || company.isBlank()) {
                continue;
            }
            preference.getExcludedCompanies().add(ExcludedCompany.of(preference, TextNormalizer.clip(company.trim(), 200),
                    TextNormalizer.clip(TextNormalizer.companyKey(company), 200)));
        }
    }

    private void touch(JobPreference preference) {
        preference.bumpVersion();
        invalidator.invalidate(preference.getCandidate().getId());
    }

    private static String join(List<? extends Enum<?>> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return String.join(",", values.stream().map(Enum::name).toList());
    }

    public static Set<EmploymentType> employmentTypes(JobPreference preference) {
        return parse(preference.getEmploymentTypes(), EmploymentType.class);
    }

    public static Set<WorkMode> workModes(JobPreference preference) {
        return parse(preference.getWorkModes(), WorkMode.class);
    }

    private static <E extends Enum<E>> Set<E> parse(String raw, Class<E> type) {
        Set<E> values = EnumSet.noneOf(type);
        if (raw == null || raw.isBlank()) {
            return values;
        }
        for (String part : raw.split(",")) {
            if (!part.isBlank()) {
                values.add(Enum.valueOf(type, part.trim()));
            }
        }
        return values;
    }

    public record LocationRequest(@Size(max = 120) String city, @Size(max = 120) String region, @Size(max = 120) String country, boolean remoteOk) {
    }

    public record PreferenceRequest(
            ExperienceLevel experienceLevel,
            List<EmploymentType> employmentTypes,
            List<WorkMode> workModes,
            Integer salaryMin,
            Integer salaryMax,
            @Size(min = 3, max = 3) String currency,
            @Size(max = 20) List<@Valid LocationRequest> locations,
            @Size(max = 20) List<@NotBlank @Size(max = 200) String> titles,
            @Size(max = 50) List<@NotBlank @Size(max = 120) String> skills,
            @Size(max = 50) List<@NotBlank @Size(max = 200) String> excludedCompanies
    ) {
    }

    public record LocationListRequest(@NotNull @Size(max = 20) List<@Valid LocationRequest> locations) {
    }

    public record TitleListRequest(@NotNull @Size(max = 20) List<@NotBlank @Size(max = 200) String> titles) {
    }

    public record SkillNameListRequest(@NotNull @Size(max = 50) List<@NotBlank @Size(max = 120) String> skills) {
    }

    public record PreferenceResponse(
            UUID id,
            ExperienceLevel experienceLevel,
            List<String> employmentTypes,
            List<String> workModes,
            Integer salaryMin,
            Integer salaryMax,
            String currency,
            long preferenceVersion,
            List<LocationResponse> locations,
            List<TitleResponse> titles,
            List<String> skills,
            List<String> excludedCompanies
    ) {
        static PreferenceResponse from(JobPreference preference) {
            return new PreferenceResponse(
                    preference.getId(),
                    preference.getExperienceLevel(),
                    split(preference.getEmploymentTypes()),
                    split(preference.getWorkModes()),
                    preference.getSalaryMin(),
                    preference.getSalaryMax(),
                    preference.getCurrency(),
                    preference.getPreferenceVersion(),
                    preference.getLocations().stream().map(LocationResponse::from).toList(),
                    preference.getTitles().stream().map(TitleResponse::from).toList(),
                    preference.getPreferredSkills().stream().map(PreferredSkill::getSkillName).toList(),
                    preference.getExcludedCompanies().stream().map(ExcludedCompany::getCompanyName).toList()
            );
        }

        private static List<String> split(String raw) {
            if (raw == null || raw.isBlank()) {
                return List.of();
            }
            List<String> values = new ArrayList<>();
            for (String part : raw.split(",")) {
                if (!part.isBlank()) {
                    values.add(part.trim());
                }
            }
            return values;
        }
    }

    public record LocationResponse(UUID id, String city, String region, String country, boolean remoteOk) {
        static LocationResponse from(PreferredLocation location) {
            return new LocationResponse(location.getId(), location.getCity(), location.getRegion(), location.getCountry(), location.isRemoteOk());
        }
    }

    public record TitleResponse(UUID id, String title, String normalizedTitle) {
        static TitleResponse from(PreferredJobTitle title) {
            return new TitleResponse(title.getId(), title.getTitle(), title.getNormalizedTitle());
        }
    }
}

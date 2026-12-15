package com.talentmatch.candidate;

import com.talentmatch.common.exception.ApiException;
import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.resume.CanonicalSkill;
import com.talentmatch.resume.ParsedResume;
import com.talentmatch.resume.SkillDictionary;
import com.talentmatch.recommendation.RecommendationInvalidator;
import com.talentmatch.user.CurrentUserService;
import com.talentmatch.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class CandidateService {

    private final CandidateProfileRepository profiles;
    private final SkillRepository skills;
    private final CurrentUserService currentUser;
    private final RecommendationInvalidator invalidator;

    public CandidateService(CandidateProfileRepository profiles, SkillRepository skills, CurrentUserService currentUser,
                            RecommendationInvalidator invalidator) {
        this.profiles = profiles;
        this.skills = skills;
        this.currentUser = currentUser;
        this.invalidator = invalidator;
    }

    @Transactional(readOnly = true)
    public CandidateProfile requireProfile() {
        User user = currentUser.requireUser();
        return profiles.findDetailedById(profiles.findByUserId(user.getId())
                        .orElseThrow(() -> ApiException.notFound("Candidate profile was not found"))
                        .getId())
                .orElseThrow(() -> ApiException.notFound("Candidate profile was not found"));
    }

    @Transactional(readOnly = true)
    public ProfileResponse get() {
        return ProfileResponse.from(requireProfile());
    }

    @Transactional
    public ProfileResponse update(ProfileUpdate request) {
        CandidateProfile profile = requireProfile();
        profile.setPhone(TextNormalizer.blankToNull(request.phone()));
        profile.setHeadline(TextNormalizer.blankToNull(request.headline()));
        profile.setSummary(TextNormalizer.blankToNull(request.summary()));
        profile.setCurrentTitle(TextNormalizer.blankToNull(request.currentTitle()));
        profile.setYearsOfExperience(request.yearsOfExperience());
        profile.setLocation(TextNormalizer.blankToNull(request.location()));
        touch(profile);
        return ProfileResponse.from(profile);
    }

    @Transactional
    public ProfileResponse replaceSkills(List<String> names) {
        CandidateProfile profile = requireProfile();
        profile.getSkills().clear();
        for (String name : names) {
            addSkill(profile, name, SkillSource.MANUAL);
        }
        touch(profile);
        return ProfileResponse.from(profile);
    }

    @Transactional
    public ProfileResponse replaceExperiences(List<ExperienceRequest> requests) {
        CandidateProfile profile = requireProfile();
        profile.getExperiences().clear();
        for (ExperienceRequest request : requests) {
            profile.getExperiences().add(CandidateExperience.of(profile, request.title().trim(), TextNormalizer.blankToNull(request.company()),
                    request.startDate(), request.endDate(), request.currentRole(), TextNormalizer.blankToNull(request.description())));
        }
        touch(profile);
        return ProfileResponse.from(profile);
    }

    @Transactional
    public ProfileResponse replaceEducation(List<EducationRequest> requests) {
        CandidateProfile profile = requireProfile();
        profile.getEducations().clear();
        for (EducationRequest request : requests) {
            profile.getEducations().add(CandidateEducation.of(profile, TextNormalizer.blankToNull(request.institution()),
                    TextNormalizer.blankToNull(request.degree()), TextNormalizer.blankToNull(request.field()), request.startYear(), request.endYear()));
        }
        touch(profile);
        return ProfileResponse.from(profile);
    }

    @Transactional
    public ProfileResponse replaceCertifications(List<CertificationRequest> requests) {
        CandidateProfile profile = requireProfile();
        profile.getCertifications().clear();
        for (CertificationRequest request : requests) {
            profile.getCertifications().add(CandidateCertification.of(profile, request.name().trim(), TextNormalizer.blankToNull(request.issuer()), request.yearAwarded()));
        }
        touch(profile);
        return ProfileResponse.from(profile);
    }

    @Transactional
    public ProfileResponse replaceProjects(List<ProjectRequest> requests) {
        CandidateProfile profile = requireProfile();
        profile.getProjects().clear();
        for (ProjectRequest request : requests) {
            profile.getProjects().add(CandidateProject.of(profile, request.name().trim(), TextNormalizer.blankToNull(request.description()), TextNormalizer.blankToNull(request.technologies())));
        }
        touch(profile);
        return ProfileResponse.from(profile);
    }

    @Transactional
    public void applyParsed(CandidateProfile profile, ParsedResume parsed, User user) {
        if (parsed.name() != null) {
            user.setFullName(parsed.name());
        }
        if (parsed.phone() != null) {
            profile.setPhone(TextNormalizer.clip(parsed.phone(), 40));
        }
        if (parsed.summary() != null) {
            profile.setSummary(parsed.summary());
        }
        if (parsed.currentTitle() != null) {
            profile.setCurrentTitle(TextNormalizer.clip(parsed.currentTitle(), 200));
            profile.setHeadline(TextNormalizer.clip(parsed.currentTitle(), 200));
        }
        if (parsed.yearsOfExperience() != null) {
            profile.setYearsOfExperience(parsed.yearsOfExperience());
        }
        profile.getExperiences().clear();
        for (ParsedResume.ExperienceDraft draft : parsed.experiences()) {
            profile.getExperiences().add(CandidateExperience.of(profile, TextNormalizer.clip(draft.title(), 200),
                    TextNormalizer.clip(draft.company(), 200), draft.startDate(), draft.endDate(), draft.currentRole(), draft.description()));
        }
        profile.getEducations().clear();
        for (ParsedResume.EducationDraft draft : parsed.education()) {
            profile.getEducations().add(CandidateEducation.of(profile, draft.institution(), draft.degree(), draft.field(), draft.startYear(), draft.endYear()));
        }
        profile.getCertifications().clear();
        for (ParsedResume.CertificationDraft draft : parsed.certifications()) {
            if (draft.name() != null && !draft.name().isBlank()) {
                profile.getCertifications().add(CandidateCertification.of(profile, draft.name(), draft.issuer(), draft.year()));
            }
        }
        profile.getProjects().clear();
        for (ParsedResume.ProjectDraft draft : parsed.projects()) {
            if (draft.name() != null && !draft.name().isBlank()) {
                profile.getProjects().add(CandidateProject.of(profile, draft.name(), draft.description(), draft.technologies()));
            }
        }
        profile.getSkills().removeIf(skill -> skill.getSource() == SkillSource.RESUME);
        profiles.flush();
        for (CanonicalSkill skill : parsed.skills()) {
            addSkill(profile, skill.displayName(), SkillSource.RESUME);
        }
        touch(profile);
    }

    private void touch(CandidateProfile profile) {
        profile.bumpVersion();
        invalidator.invalidate(profile.getId());
    }

    private void addSkill(CandidateProfile profile, String raw, SkillSource source) {
        Skill skill = resolve(raw);
        if (skill == null) {
            return;
        }
        for (CandidateSkill existing : profile.getSkills()) {
            if (existing.getSkill().getNormalizedName().equals(skill.getNormalizedName())) {
                if (source == SkillSource.MANUAL) {
                    existing.setSource(SkillSource.MANUAL);
                }
                return;
            }
        }
        profile.getSkills().add(CandidateSkill.of(profile, skill, source));
    }

    private Skill resolve(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        var known = SkillDictionary.normalize(raw);
        String key = known.map(CanonicalSkill::normalizedName).orElseGet(() -> TextNormalizer.skillKey(raw));
        if (key.isBlank()) {
            return null;
        }
        String display = known.map(CanonicalSkill::displayName).orElseGet(() -> TextNormalizer.clip(raw.trim(), 120));
        SkillCategory category = known.map(CanonicalSkill::category).orElse(SkillCategory.OTHER);
        return skills.findByNormalizedName(key).orElseGet(() -> skills.save(new Skill(key, display, category)));
    }

    public record ProfileUpdate(
            @Size(max = 40) String phone,
            @Size(max = 200) String headline,
            @Size(max = 4000) String summary,
            @Size(max = 200) String currentTitle,
            @DecimalMin("0.0") @DecimalMax("80.0") Double yearsOfExperience,
            @Size(max = 200) String location
    ) {
    }

    public record SkillListRequest(@NotNull @Size(max = 50) List<@NotBlank @Size(max = 120) String> skills) {
    }

    public record ExperienceRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 200) String company,
            LocalDate startDate,
            LocalDate endDate,
            boolean currentRole,
            @Size(max = 4000) String description
    ) {
    }

    public record ExperienceListRequest(@NotNull @Size(max = 30) List<@Valid ExperienceRequest> experiences) {
    }

    public record EducationRequest(
            @Size(max = 200) String institution,
            @Size(max = 200) String degree,
            @Size(max = 200) String field,
            Integer startYear,
            Integer endYear
    ) {
    }

    public record EducationListRequest(@NotNull @Size(max = 20) List<@Valid EducationRequest> education) {
    }

    public record CertificationRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 200) String issuer,
            Integer yearAwarded
    ) {
    }

    public record CertificationListRequest(@NotNull @Size(max = 20) List<@Valid CertificationRequest> certifications) {
    }

    public record ProjectRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 4000) String description,
            @Size(max = 500) String technologies
    ) {
    }

    public record ProjectListRequest(@NotNull @Size(max = 20) List<@Valid ProjectRequest> projects) {
    }

    public record ProfileResponse(
            UUID id,
            String email,
            String fullName,
            String phone,
            String headline,
            String summary,
            String currentTitle,
            Double yearsOfExperience,
            String location,
            long profileVersion,
            List<SkillResponse> skills,
            List<ExperienceResponse> experiences,
            List<EducationResponse> education,
            List<CertificationResponse> certifications,
            List<ProjectResponse> projects
    ) {
        public static ProfileResponse from(CandidateProfile profile) {
            return new ProfileResponse(
                    profile.getId(),
                    profile.getUser().getEmail(),
                    profile.getUser().getFullName(),
                    profile.getPhone(),
                    profile.getHeadline(),
                    profile.getSummary(),
                    profile.getCurrentTitle(),
                    profile.getYearsOfExperience(),
                    profile.getLocation(),
                    profile.getProfileVersion(),
                    profile.getSkills().stream().map(SkillResponse::from).toList(),
                    profile.getExperiences().stream().map(ExperienceResponse::from).toList(),
                    profile.getEducations().stream().map(EducationResponse::from).toList(),
                    profile.getCertifications().stream().map(CertificationResponse::from).toList(),
                    profile.getProjects().stream().map(ProjectResponse::from).toList()
            );
        }
    }

    public record SkillResponse(UUID id, String name, String category, SkillSource source) {
        static SkillResponse from(CandidateSkill skill) {
            return new SkillResponse(skill.getId(), skill.getSkill().getDisplayName(), skill.getSkill().getCategory().name(), skill.getSource());
        }
    }

    public record ExperienceResponse(UUID id, String title, String company, LocalDate startDate, LocalDate endDate, boolean currentRole, String description) {
        static ExperienceResponse from(CandidateExperience experience) {
            return new ExperienceResponse(experience.getId(), experience.getTitle(), experience.getCompany(), experience.getStartDate(), experience.getEndDate(), experience.isCurrentRole(), experience.getDescription());
        }
    }

    public record EducationResponse(UUID id, String institution, String degree, String field, Integer startYear, Integer endYear) {
        static EducationResponse from(CandidateEducation education) {
            return new EducationResponse(education.getId(), education.getInstitution(), education.getDegree(), education.getField(), education.getStartYear(), education.getEndYear());
        }
    }

    public record CertificationResponse(UUID id, String name, String issuer, Integer yearAwarded) {
        static CertificationResponse from(CandidateCertification certification) {
            return new CertificationResponse(certification.getId(), certification.getName(), certification.getIssuer(), certification.getYearAwarded());
        }
    }

    public record ProjectResponse(UUID id, String name, String description, String technologies) {
        static ProjectResponse from(CandidateProject project) {
            return new ProjectResponse(project.getId(), project.getName(), project.getDescription(), project.getTechnologies());
        }
    }
}

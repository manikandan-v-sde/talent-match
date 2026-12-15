package com.talentmatch.resume;

import java.time.LocalDate;
import java.util.List;

public record ParsedResume(
        String name,
        String email,
        String phone,
        String summary,
        String currentTitle,
        List<String> previousTitles,
        List<CanonicalSkill> skills,
        Double yearsOfExperience,
        List<EducationDraft> education,
        List<CertificationDraft> certifications,
        List<ProjectDraft> projects,
        List<ExperienceDraft> experiences
) {
    public record ExperienceDraft(String title, String company, LocalDate startDate, LocalDate endDate, boolean currentRole, String description) {
    }

    public record EducationDraft(String institution, String degree, String field, Integer startYear, Integer endYear) {
    }

    public record CertificationDraft(String name, String issuer, Integer year) {
    }

    public record ProjectDraft(String name, String description, String technologies) {
    }
}

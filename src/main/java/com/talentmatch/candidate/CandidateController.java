package com.talentmatch.candidate;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/candidate")
public class CandidateController {

    private final CandidateService candidates;

    public CandidateController(CandidateService candidates) {
        this.candidates = candidates;
    }

    @GetMapping
    public CandidateService.ProfileResponse get() {
        return candidates.get();
    }

    @PutMapping
    public CandidateService.ProfileResponse update(@Valid @RequestBody CandidateService.ProfileUpdate request) {
        return candidates.update(request);
    }

    @PutMapping("/skills")
    public CandidateService.ProfileResponse skills(@Valid @RequestBody CandidateService.SkillListRequest request) {
        return candidates.replaceSkills(request.skills());
    }

    @PutMapping("/experiences")
    public CandidateService.ProfileResponse experiences(@Valid @RequestBody CandidateService.ExperienceListRequest request) {
        return candidates.replaceExperiences(request.experiences());
    }

    @PutMapping("/education")
    public CandidateService.ProfileResponse education(@Valid @RequestBody CandidateService.EducationListRequest request) {
        return candidates.replaceEducation(request.education());
    }

    @PutMapping("/certifications")
    public CandidateService.ProfileResponse certifications(@Valid @RequestBody CandidateService.CertificationListRequest request) {
        return candidates.replaceCertifications(request.certifications());
    }

    @PutMapping("/projects")
    public CandidateService.ProfileResponse projects(@Valid @RequestBody CandidateService.ProjectListRequest request) {
        return candidates.replaceProjects(request.projects());
    }
}

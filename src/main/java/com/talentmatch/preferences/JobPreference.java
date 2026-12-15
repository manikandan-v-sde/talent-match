package com.talentmatch.preferences;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.common.persistence.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "job_preferences")
public class JobPreference extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false, unique = true)
    private CandidateProfile candidate;

    @Enumerated(EnumType.STRING)
    @Column(name = "experience_level", length = 20)
    private ExperienceLevel experienceLevel;

    @Column(name = "employment_types", length = 200)
    private String employmentTypes;

    @Column(name = "work_modes", length = 100)
    private String workModes;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @Column(length = 3)
    private String currency;

    @Column(name = "preference_version", nullable = false)
    private long preferenceVersion = 1L;

    @OneToMany(mappedBy = "preference", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 16)
    private List<PreferredLocation> locations = new ArrayList<>();

    @OneToMany(mappedBy = "preference", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 16)
    private List<PreferredJobTitle> titles = new ArrayList<>();

    @OneToMany(mappedBy = "preference", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 16)
    private List<ExcludedCompany> excludedCompanies = new ArrayList<>();

    @OneToMany(mappedBy = "preference", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 16)
    private List<PreferredSkill> preferredSkills = new ArrayList<>();

    protected JobPreference() {
    }

    public static JobPreference forCandidate(CandidateProfile candidate) {
        JobPreference preference = new JobPreference();
        preference.candidate = candidate;
        preference.currency = "USD";
        preference.workModes = "REMOTE,HYBRID,ONSITE";
        preference.employmentTypes = "FULL_TIME";
        return preference;
    }

    public void bumpVersion() {
        this.preferenceVersion++;
    }

    public CandidateProfile getCandidate() {
        return candidate;
    }

    public ExperienceLevel getExperienceLevel() {
        return experienceLevel;
    }

    public void setExperienceLevel(ExperienceLevel experienceLevel) {
        this.experienceLevel = experienceLevel;
    }

    public String getEmploymentTypes() {
        return employmentTypes;
    }

    public void setEmploymentTypes(String employmentTypes) {
        this.employmentTypes = employmentTypes;
    }

    public String getWorkModes() {
        return workModes;
    }

    public void setWorkModes(String workModes) {
        this.workModes = workModes;
    }

    public Integer getSalaryMin() {
        return salaryMin;
    }

    public void setSalaryMin(Integer salaryMin) {
        this.salaryMin = salaryMin;
    }

    public Integer getSalaryMax() {
        return salaryMax;
    }

    public void setSalaryMax(Integer salaryMax) {
        this.salaryMax = salaryMax;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public long getPreferenceVersion() {
        return preferenceVersion;
    }

    public List<PreferredLocation> getLocations() {
        return locations;
    }

    public List<PreferredJobTitle> getTitles() {
        return titles;
    }

    public List<ExcludedCompany> getExcludedCompanies() {
        return excludedCompanies;
    }

    public List<PreferredSkill> getPreferredSkills() {
        return preferredSkills;
    }
}

package com.talentmatch.candidate;

import com.talentmatch.common.persistence.BaseEntity;
import com.talentmatch.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "candidate_profiles")
public class CandidateProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(length = 40)
    private String phone;

    @Column(length = 200)
    private String headline;

    @Column(columnDefinition = "text")
    private String summary;

    @Column(name = "current_title", length = 200)
    private String currentTitle;

    @Column(name = "years_of_experience")
    private Double yearsOfExperience;

    @Column(length = 200)
    private String location;

    @Column(name = "profile_version", nullable = false)
    private long profileVersion = 1L;

    @OneToMany(mappedBy = "candidate", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 32)
    private List<CandidateSkill> skills = new ArrayList<>();

    @OneToMany(mappedBy = "candidate", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 32)
    private List<CandidateExperience> experiences = new ArrayList<>();

    @OneToMany(mappedBy = "candidate", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 32)
    private List<CandidateEducation> educations = new ArrayList<>();

    @OneToMany(mappedBy = "candidate", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 32)
    private List<CandidateCertification> certifications = new ArrayList<>();

    @OneToMany(mappedBy = "candidate", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 32)
    private List<CandidateProject> projects = new ArrayList<>();

    protected CandidateProfile() {
    }

    public static CandidateProfile forUser(User user) {
        CandidateProfile profile = new CandidateProfile();
        profile.user = user;
        return profile;
    }

    public void bumpVersion() {
        this.profileVersion++;
    }

    public User getUser() {
        return user;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getHeadline() {
        return headline;
    }

    public void setHeadline(String headline) {
        this.headline = headline;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getCurrentTitle() {
        return currentTitle;
    }

    public void setCurrentTitle(String currentTitle) {
        this.currentTitle = currentTitle;
    }

    public Double getYearsOfExperience() {
        return yearsOfExperience;
    }

    public void setYearsOfExperience(Double yearsOfExperience) {
        this.yearsOfExperience = yearsOfExperience;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public long getProfileVersion() {
        return profileVersion;
    }

    public List<CandidateSkill> getSkills() {
        return skills;
    }

    public List<CandidateExperience> getExperiences() {
        return experiences;
    }

    public List<CandidateEducation> getEducations() {
        return educations;
    }

    public List<CandidateCertification> getCertifications() {
        return certifications;
    }

    public List<CandidateProject> getProjects() {
        return projects;
    }
}

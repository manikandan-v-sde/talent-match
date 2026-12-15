package com.talentmatch.candidate;

import com.talentmatch.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "candidate_certifications")
public class CandidateCertification extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private CandidateProfile candidate;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 200)
    private String issuer;

    @Column(name = "year_awarded")
    private Integer yearAwarded;

    protected CandidateCertification() {
    }

    public static CandidateCertification of(CandidateProfile candidate, String name, String issuer, Integer year) {
        CandidateCertification row = new CandidateCertification();
        row.candidate = candidate;
        row.name = name;
        row.issuer = issuer;
        row.yearAwarded = year;
        return row;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public Integer getYearAwarded() {
        return yearAwarded;
    }

    public void setYearAwarded(Integer yearAwarded) {
        this.yearAwarded = yearAwarded;
    }

    public CandidateProfile getCandidate() {
        return candidate;
    }
}

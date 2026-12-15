package com.talentmatch.preferences;

import com.talentmatch.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "excluded_companies")
public class ExcludedCompany extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "preference_id", nullable = false)
    private JobPreference preference;

    @Column(name = "company_name", nullable = false, length = 200)
    private String companyName;

    @Column(name = "normalized_name", nullable = false, length = 200)
    private String normalizedName;

    protected ExcludedCompany() {
    }

    public static ExcludedCompany of(JobPreference preference, String companyName, String normalizedName) {
        ExcludedCompany row = new ExcludedCompany();
        row.preference = preference;
        row.companyName = companyName;
        row.normalizedName = normalizedName;
        return row;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getNormalizedName() {
        return normalizedName;
    }
}

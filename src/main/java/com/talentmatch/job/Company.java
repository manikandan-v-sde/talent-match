package com.talentmatch.job;

import com.talentmatch.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "companies")
public class Company extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "normalized_name", nullable = false, unique = true, length = 200)
    private String normalizedName;

    protected Company() {
    }

    public Company(String name, String normalizedName) {
        this.name = name;
        this.normalizedName = normalizedName;
    }

    public String getName() {
        return name;
    }

    public String getNormalizedName() {
        return normalizedName;
    }
}

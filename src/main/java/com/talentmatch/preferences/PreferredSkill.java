package com.talentmatch.preferences;

import com.talentmatch.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "preferred_skills")
public class PreferredSkill extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "preference_id", nullable = false)
    private JobPreference preference;

    @Column(name = "skill_name", nullable = false, length = 120)
    private String skillName;

    @Column(name = "normalized_name", nullable = false, length = 120)
    private String normalizedName;

    protected PreferredSkill() {
    }

    public static PreferredSkill of(JobPreference preference, String skillName, String normalizedName) {
        PreferredSkill row = new PreferredSkill();
        row.preference = preference;
        row.skillName = skillName;
        row.normalizedName = normalizedName;
        return row;
    }

    public String getSkillName() {
        return skillName;
    }

    public String getNormalizedName() {
        return normalizedName;
    }
}

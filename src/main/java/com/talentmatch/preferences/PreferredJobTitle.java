package com.talentmatch.preferences;

import com.talentmatch.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "preferred_job_titles")
public class PreferredJobTitle extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "preference_id", nullable = false)
    private JobPreference preference;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "normalized_title", nullable = false, length = 200)
    private String normalizedTitle;

    protected PreferredJobTitle() {
    }

    public static PreferredJobTitle of(JobPreference preference, String title, String normalizedTitle) {
        PreferredJobTitle row = new PreferredJobTitle();
        row.preference = preference;
        row.title = title;
        row.normalizedTitle = normalizedTitle;
        return row;
    }

    public String getTitle() {
        return title;
    }

    public String getNormalizedTitle() {
        return normalizedTitle;
    }
}

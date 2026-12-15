package com.talentmatch.preferences;

import com.talentmatch.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "preferred_locations")
public class PreferredLocation extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "preference_id", nullable = false)
    private JobPreference preference;

    @Column(length = 120)
    private String city;

    @Column(length = 120)
    private String region;

    @Column(length = 120)
    private String country;

    @Column(name = "remote_ok", nullable = false)
    private boolean remoteOk;

    protected PreferredLocation() {
    }

    public static PreferredLocation of(JobPreference preference, String city, String region, String country, boolean remoteOk) {
        PreferredLocation row = new PreferredLocation();
        row.preference = preference;
        row.city = city;
        row.region = region;
        row.country = country;
        row.remoteOk = remoteOk;
        return row;
    }

    public String getCity() {
        return city;
    }

    public String getRegion() {
        return region;
    }

    public String getCountry() {
        return country;
    }

    public boolean isRemoteOk() {
        return remoteOk;
    }
}

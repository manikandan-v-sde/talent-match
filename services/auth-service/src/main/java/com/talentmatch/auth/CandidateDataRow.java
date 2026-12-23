package com.talentmatch.auth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.candidate.CandidateData;
import com.talentmatch.candidate.CandidatePreferences;
import com.talentmatch.candidate.CandidateProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "candidate_data")
class CandidateDataRow {
    @Id
    @Column(name = "user_id")
    private UUID userId;
    @Column(name = "profile_json", nullable = false, columnDefinition = "TEXT")
    private String profileJson;
    @Column(name = "preferences_json", nullable = false, columnDefinition = "TEXT")
    private String preferencesJson;
    @Column(name = "profile_confirmed", nullable = false)
    private boolean profileConfirmed;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CandidateDataRow() {
    }

    static CandidateDataRow create(UUID userId, CandidateData data, ObjectMapper mapper) {
        CandidateDataRow row = new CandidateDataRow();
        row.userId = userId;
        row.setData(data, mapper);
        return row;
    }

    CandidateData toData(ObjectMapper mapper) {
        try {
            return new CandidateData(
                    mapper.readValue(profileJson, CandidateProfile.class),
                    mapper.readValue(preferencesJson, CandidatePreferences.class),
                    profileConfirmed
            );
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Stored candidate data is invalid", ex);
        }
    }

    void setData(CandidateData data, ObjectMapper mapper) {
        try {
            profileJson = mapper.writeValueAsString(data.profile());
            preferencesJson = mapper.writeValueAsString(data.preferences());
            profileConfirmed = data.profileConfirmed();
            updatedAt = Instant.now();
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Candidate data could not be stored", ex);
        }
    }
}

interface CandidateDataRepository extends JpaRepository<CandidateDataRow, UUID> {
}

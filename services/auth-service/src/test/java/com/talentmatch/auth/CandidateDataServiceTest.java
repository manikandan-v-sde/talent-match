package com.talentmatch.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.candidate.CandidateData;
import com.talentmatch.candidate.CandidatePreferences;
import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.security.ApiException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CandidateDataServiceTest {

    private final CandidateDataRepository repository = mock(CandidateDataRepository.class);
    private final CandidateDataService service = new CandidateDataService(repository, new ObjectMapper());
    private final UUID userId = UUID.randomUUID();

    @Test
    void missingProfileReturnsEmptyDataWithoutCreatingDatabaseRow() {
        when(repository.findById(userId)).thenReturn(Optional.empty());

        assertEquals(CandidateData.empty(), service.data(userId));
        assertFalse(service.data(userId).profileConfirmed());
    }

    @Test
    void profileAndPreferencesUpdatesPreserveEachOthersValues() {
        AtomicReference<CandidateDataRow> stored = new AtomicReference<>();
        when(repository.findById(userId)).thenAnswer(invocation -> Optional.ofNullable(stored.get()));
        when(repository.save(any(CandidateDataRow.class))).thenAnswer(invocation -> {
            CandidateDataRow row = invocation.getArgument(0);
            stored.set(row);
            return row;
        });

        CandidateProfile profile = new CandidateProfile(List.of("Java"), 4.0, "Developer", List.of("Engineer"));
        CandidatePreferences preferences = new CandidatePreferences(
                List.of("Kotlin"), List.of("Backend Engineer"), null, List.of(),
                java.util.Set.of(), java.util.Set.of(), null, null, List.of()
        );
        service.updateProfile(userId, profile);
        service.updatePreferences(userId, preferences);

        CandidateData actual = service.data(userId);
        assertEquals(profile, actual.profile());
        assertEquals(preferences, actual.preferences());
        assertTrue(actual.profileConfirmed());
    }

    @Test
    void invalidSalaryRangeIsRejected() {
        CandidatePreferences invalid = new CandidatePreferences(
                List.of(), List.of(), null, List.of(), java.util.Set.of(), java.util.Set.of(),
                200, 100, List.of()
        );

        assertThrows(ApiException.class, () -> service.updatePreferences(userId, invalid));
    }
}

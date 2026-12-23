package com.talentmatch.resume;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LatestParsedResumeTest {

    private final ResumeRepository repository = mock(ResumeRepository.class);
    private final ResumeService resumes = new ResumeService(
            repository, null, null, new ObjectMapper(), "temp-resumes"
    );

    @Test
    void returnsTheParsedResumeForTheRequestedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        ParsedResume parsed = new ParsedResume(
                "Candidate", null, null, null, "Backend Engineer", java.util.List.of(),
                java.util.List.of(), 3.0, java.util.List.of(), java.util.List.of(),
                java.util.List.of(), java.util.List.of()
        );
        ResumeEntity row = ResumeEntity.pending(userId, "resume.docx", "application/docx", 10);
        row.complete(new ObjectMapper().writeValueAsString(parsed));
        when(repository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, "COMPLETED"))
                .thenReturn(Optional.of(row));

        assertEquals(Optional.of(parsed), resumes.latestParsed(userId));
        verify(repository).findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, "COMPLETED");
    }

    @Test
    void returnsEmptyWhenUserHasNoCompletedResume() {
        UUID userId = UUID.randomUUID();
        when(repository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, "COMPLETED"))
                .thenReturn(Optional.empty());

        assertTrue(resumes.latestParsed(userId).isEmpty());
    }
}

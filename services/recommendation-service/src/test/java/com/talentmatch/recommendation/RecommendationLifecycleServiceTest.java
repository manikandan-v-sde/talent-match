package com.talentmatch.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.security.ApiException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecommendationLifecycleServiceTest {

    private final JobCatalogClient catalog = mock(JobCatalogClient.class);
    private final FeedbackRepository feedback = mock(FeedbackRepository.class);
    private final RecommendationRepository recommendations = mock(RecommendationRepository.class);
    private final SavedJobRepository savedJobs = mock(SavedJobRepository.class);
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final RecommendationLifecycleService service = new RecommendationLifecycleService(
            catalog, feedback, recommendations, savedJobs, applications, new ObjectMapper());

    @Test
    void duplicateSavedJobReturnsConflictWithoutFetchingJob() {
        UUID userId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        when(savedJobs.findByUserIdAndJobId(userId, jobId)).thenReturn(Optional.of(mock(SavedJobRecord.class)));

        ApiException error = assertThrows(ApiException.class, () -> service.saveJob(userId, jobId));

        assertEquals(409, error.status());
        verify(catalog, never()).getJob(jobId);
    }

    @Test
    void applicationUpdatesAreScopedToTheAuthenticatedUser() {
        UUID userId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        when(applications.findByIdAndUserId(applicationId, userId)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class,
                () -> service.updateApplication(userId, applicationId, ApplicationStatus.OFFER, null));

        assertEquals(404, error.status());
        verify(applications).findByIdAndUserId(applicationId, userId);
    }

    @Test
    void duplicateApplicationReturnsConflictWithoutFetchingJob() {
        UUID userId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        when(applications.findByUserIdAndJobId(userId, jobId))
                .thenReturn(Optional.of(mock(ApplicationRecord.class)));

        ApiException error = assertThrows(ApiException.class, () -> service.apply(userId, jobId, null));

        assertEquals(409, error.status());
        verify(catalog, never()).getJob(jobId);
    }

    @Test
    void dismissalRemovesTheCurrentRecommendationForThatUser() {
        UUID userId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        JobCatalogClient.JobItem job = new JobCatalogClient.JobItem(
                jobId, "Backend Engineer", "Northwind", "Description", "Remote",
                null, null, null, null, null, null, null, null,
                Instant.now(), null, "https://example.com", null, null
        );
        when(catalog.getJob(jobId)).thenReturn(job);

        service.submitFeedback(userId, jobId, FeedbackType.DISMISS, "Not a fit");

        verify(recommendations).deleteByUserIdAndJobId(userId, jobId);
        verify(feedback).save(any(FeedbackRecord.class));
    }
}

package com.talentmatch.recommendation;

import com.talentmatch.candidate.CandidateData;
import com.talentmatch.candidate.CandidatePreferences;
import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateLocation;
import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.preferences.WorkMode;
import com.talentmatch.resume.CanonicalSkill;
import com.talentmatch.resume.ParsedResume;
import com.talentmatch.security.ApiException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecommendationServiceTest {

    private final JobCatalogClient catalog = mock(JobCatalogClient.class);
    private final CandidateDataClient candidateData = mock(CandidateDataClient.class);
    private final FeedbackRepository feedback = mock(FeedbackRepository.class);
    private final RecommendationPersistence persistence = mock(RecommendationPersistence.class);
    private final RecommendationService service = new RecommendationService(catalog, candidateData, feedback, persistence);

    RecommendationServiceTest() {
        when(persistence.replace(eq(userId), anyList())).thenAnswer(invocation -> invocation.getArgument(1));
    }

    @Test
    void ranksSkillAndTitleMatchFirstAndFiltersExpiredAndExcludedCompanies() {
        JobCatalogClient.JobItem matching = job(
                "Backend Software Engineer", "Northwind Labs", List.of("Java", "Spring Boot"),
                List.of("PostgreSQL"), null
        );
        JobCatalogClient.JobItem unrelated = job(
                "Product Designer", "Pixel Ferry", List.of("Figma"), List.of(), null
        );
        JobCatalogClient.JobItem expired = job(
                "Backend Software Engineer", "Old Company", List.of("Java"), List.of(),
                Instant.now().minusSeconds(1)
        );
        JobCatalogClient.JobItem excluded = job(
                "Backend Software Engineer", "Blocked Inc", List.of("Java"), List.of(), null
        );
        when(catalog.activeJobs()).thenReturn(List.of(matching, unrelated, expired, excluded));
        when(feedback.findAllByUserId(userId)).thenReturn(List.of());
        when(candidateData.load(userId)).thenReturn(new CandidateDataClient.CandidateSnapshot(
                new CandidateData(
                        new CandidateProfile(List.of("Java", "Spring Boot"), 5.0, "Backend Software Engineer", List.of()),
                        new CandidatePreferences(List.of("PostgreSQL"), List.of("Backend Software Engineer"),
                                ExperienceLevel.MID, List.of(new CandidateLocation(null, null, null, true)),
                                Set.of(EmploymentType.FULL_TIME), Set.of(WorkMode.REMOTE), 100000, 200000,
                                List.of("Blocked Inc")),
                        true
                ),
                null
        ));

        List<RecommendationService.RecommendationResponse> results = service.recommend(
                userId, new RecommendationService.RecommendationRequest(10)
        );

        assertEquals(2, results.size());
        assertEquals(matching.id(), results.get(0).jobId());
        assertEquals("Java", results.get(0).breakdown().matchedSkills().get(0));
    }

    @Test
    void usesSkillsFromLatestParsedResumeWhenCandidateHasNoConfirmedSkills() {
        JobCatalogClient.JobItem matching = job(
                "Backend Software Engineer", "Northwind Labs", List.of("Java"), List.of(), null
        );
        when(catalog.activeJobs()).thenReturn(List.of(matching));
        when(feedback.findAllByUserId(userId)).thenReturn(List.of());
        when(candidateData.load(userId)).thenReturn(new CandidateDataClient.CandidateSnapshot(
                CandidateData.empty(),
                new ParsedResume("Candidate", null, null, null, "Backend Developer", List.of(),
                        List.of(new CanonicalSkill("java", "Java", null)), 4.0,
                        List.of(), List.of(), List.of(), List.of())
        ));

        List<RecommendationService.RecommendationResponse> results = service.recommend(
                userId, new RecommendationService.RecommendationRequest(5)
        );

        assertEquals(1, results.size());
        assertEquals("Java", results.get(0).breakdown().matchedSkills().get(0));
    }

    @Test
    void confirmedEmptyProfileDoesNotRepopulateSkillsFromResume() {
        JobCatalogClient.JobItem matching = job(
                "Backend Software Engineer", "Northwind Labs", List.of("Java"), List.of(), null
        );
        when(catalog.activeJobs()).thenReturn(List.of(matching));
        when(feedback.findAllByUserId(userId)).thenReturn(List.of());
        when(candidateData.load(userId)).thenReturn(new CandidateDataClient.CandidateSnapshot(
                new CandidateData(CandidateProfile.empty(), CandidatePreferences.empty(), true),
                new ParsedResume("Candidate", null, null, null, "Backend Developer", List.of(),
                        List.of(new CanonicalSkill("java", "Java", null)), 4.0,
                        List.of(), List.of(), List.of(), List.of())
        ));

        List<RecommendationService.RecommendationResponse> results = service.recommend(
                userId, new RecommendationService.RecommendationRequest(5)
        );

        assertEquals(1, results.size());
        assertEquals(List.of(), results.get(0).breakdown().matchedSkills());
    }

    @Test
    void surfacesJobCatalogUnavailableFailure() {
        when(candidateData.load(userId)).thenReturn(new CandidateDataClient.CandidateSnapshot(CandidateData.empty(), null));
        when(feedback.findAllByUserId(userId)).thenReturn(List.of());
        when(catalog.activeJobs()).thenThrow(ApiException.unavailable("Job discovery service is unavailable"));

        assertThrows(ApiException.class, () -> service.recommend(
                userId, new RecommendationService.RecommendationRequest(5)
        ));
    }

    @Test
    void excludesDismissedJobsFromGeneratedAndPersistedRecommendations() {
        JobCatalogClient.JobItem matching = job(
                "Backend Software Engineer", "Northwind Labs", List.of("Java"), List.of(), null
        );
        when(candidateData.load(userId)).thenReturn(new CandidateDataClient.CandidateSnapshot(CandidateData.empty(), null));
        when(feedback.findAllByUserId(userId)).thenReturn(List.of(FeedbackRecord.create(
                userId, matching.id(), matching.title(), FeedbackType.DISMISS, null, Instant.now()
        )));
        when(catalog.activeJobs()).thenReturn(List.of(matching));

        List<RecommendationService.RecommendationResponse> results = service.recommend(
                userId, new RecommendationService.RecommendationRequest(5)
        );

        assertEquals(List.of(), results);
    }

    private final java.util.UUID userId = UUID.randomUUID();

    private static JobCatalogClient.JobItem job(String title, String company, List<String> required,
                                                 List<String> preferred, Instant expiresAt) {
        return new JobCatalogClient.JobItem(
                UUID.randomUUID(), title, company, "Description", "Remote",
                EmploymentType.FULL_TIME, ExperienceLevel.MID, 2.0, 6.0,
                120000, 180000, "USD", RemoteStatus.REMOTE, Instant.now(),
                expiresAt, "https://example.com/job", required, preferred
        );
    }
}

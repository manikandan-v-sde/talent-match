package com.talentmatch.recommendation;

import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.preferences.WorkMode;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecommendationEngineTest {

    private final RecommendationEngine engine = new RecommendationEngine();
    private final ScoringWeights weights = new ScoringWeights(0.25, 0.15, 0.20, 0.15, 0.15, 0.10);

    @Test
    void ranksStrongerSkillAndTitleMatchFirstAndListsMissingSkills() {
        MatchInput.CandidateView candidate = candidate();
        MatchInput.JobView backend = job("backend", "Backend Software Engineer", "northwind labs", "Northwind Labs",
                "Remote", RemoteStatus.REMOTE, EmploymentType.FULL_TIME, 3d, 6d, 140000, 180000,
                Set.of("java", "spring boot", "postgresql"), Set.of("redis", "docker"), false, Instant.parse("2026-01-02T00:00:00Z"));
        MatchInput.JobView senior = job("senior", "Senior Java Engineer", "clocktower", "Clocktower",
                "Remote", RemoteStatus.REMOTE, EmploymentType.FULL_TIME, 6d, 10d, 170000, 210000,
                Set.of("java", "kafka", "aws"), Set.of("kubernetes"), false, Instant.parse("2026-01-01T00:00:00Z"));
        MatchInput.JobView designer = job("designer", "Product Designer", "pixel", "Pixel",
                "New York", RemoteStatus.ONSITE, EmploymentType.FULL_TIME, 3d, 7d, 120000, 150000,
                Set.of("figma"), Set.of(), false, Instant.parse("2026-01-03T00:00:00Z"));
        MatchInput.JobView expired = job("expired", "Backend Software Engineer", "archive", "Archive",
                "Remote", RemoteStatus.REMOTE, EmploymentType.FULL_TIME, 3d, 6d, 140000, 180000,
                Set.of("java", "spring boot", "postgresql"), Set.of("redis"), true, Instant.parse("2026-01-04T00:00:00Z"));

        List<ScoredMatch> ranked = engine.rank(candidate, List.of(designer, expired, senior, backend), weights, 10);

        assertEquals("backend", ranked.get(0).jobId());
        assertTrue(ranked.get(0).breakdown().overall() > ranked.get(1).breakdown().overall());
        assertTrue(ranked.stream().noneMatch(match -> match.jobId().equals("expired")));
        ScoredMatch seniorMatch = ranked.stream().filter(match -> match.jobId().equals("senior")).findFirst().orElseThrow();
        assertTrue(seniorMatch.breakdown().missingRequiredSkills().contains("Kafka"));
        assertTrue(ranked.get(0).explanation().contains("Missing") || ranked.get(0).breakdown().missingRequiredSkills().isEmpty());
        assertTrue(ranked.get(0).breakdown().matchedSkills().contains("Java"));
        assertTrue(ranked.get(0).breakdown().overall() >= 0 && ranked.get(0).breakdown().overall() <= 100);
    }

    @Test
    void skipsExcludedCompaniesAndBreaksTiesByRecency() {
        MatchInput.CandidateView candidate = candidate();
        MatchInput.JobView excluded = job("excluded", "Backend Software Engineer", "blocked co", "Blocked Co",
                "Remote", RemoteStatus.REMOTE, EmploymentType.FULL_TIME, 3d, 6d, 140000, 180000,
                Set.of("java"), Set.of(), false, Instant.parse("2026-01-05T00:00:00Z"));
        MatchInput.CandidateView withExclusion = new MatchInput.CandidateView(
                candidate.skills(), candidate.skillLabels(), candidate.years(), candidate.currentTitle(), candidate.historyTitles(),
                candidate.experienceLevel(), candidate.preferredTitles(), candidate.preferredSkills(), candidate.locations(),
                candidate.employmentTypes(), candidate.workModes(), candidate.salaryMin(), candidate.salaryMax(),
                Set.of("blocked co"), Map.of(), Map.of());
        assertTrue(engine.rank(withExclusion, List.of(excluded), weights, 10).isEmpty());

        MatchInput.JobView older = neutral("older", Instant.parse("2026-01-01T00:00:00Z"));
        MatchInput.JobView newer = neutral("newer", Instant.parse("2026-02-01T00:00:00Z"));
        List<ScoredMatch> tied = engine.rank(candidate, List.of(older, newer), weights, 10);
        assertEquals("newer", tied.get(0).jobId());
        assertEquals(tied.get(0).breakdown().overall(), tied.get(1).breakdown().overall());
    }

    @Test
    void explainsIncompleteProfileWithoutInventingSkills() {
        MatchInput.CandidateView empty = new MatchInput.CandidateView(
                Set.of(), Map.of(), null, null, List.of(), null, List.of(), Set.of(), List.of(),
                Set.of(), Set.of(), null, null, Set.of(), Map.of(), Map.of());
        MatchInput.JobView job = job("job", "Backend Software Engineer", "northwind", "Northwind",
                "Remote", RemoteStatus.REMOTE, EmploymentType.FULL_TIME, 3d, 6d, null, null,
                Set.of("java"), Set.of(), false, Instant.parse("2026-01-01T00:00:00Z"));
        ScoredMatch match = engine.score(empty, job, weights);
        assertTrue(match.breakdown().missingRequiredSkills().contains("Java"));
        assertTrue(match.explanation().contains("no skills"));
        assertFalse(match.breakdown().matchedSkills().contains("Kafka"));
    }

    @Test
    void appliesExplainableTitleFeedback() {
        MatchInput.CandidateView candidate = candidate();
        MatchInput.CandidateView penalized = new MatchInput.CandidateView(
                candidate.skills(), candidate.skillLabels(), candidate.years(), candidate.currentTitle(), candidate.historyTitles(),
                candidate.experienceLevel(), candidate.preferredTitles(), candidate.preferredSkills(), candidate.locations(),
                candidate.employmentTypes(), candidate.workModes(), candidate.salaryMin(), candidate.salaryMax(),
                Set.of(), Map.of(), Map.of("software engineer", 1));
        MatchInput.JobView job = job("backend", "Backend Software Engineer", "northwind labs", "Northwind Labs",
                "Remote", RemoteStatus.REMOTE, EmploymentType.FULL_TIME, 3d, 6d, 140000, 180000,
                Set.of("java"), Set.of(), false, Instant.parse("2026-01-01T00:00:00Z"));
        double base = engine.score(candidate, job, weights).breakdown().overall();
        ScoredMatch adjusted = engine.score(penalized, job, weights);
        assertTrue(adjusted.breakdown().overall() < base);
        assertTrue(adjusted.explanation().contains("not-relevant"));
    }

    private static MatchInput.CandidateView candidate() {
        return new MatchInput.CandidateView(
                Set.of("java", "spring boot", "postgresql", "redis", "docker", "aws"),
                Map.of("java", "Java", "spring boot", "Spring Boot", "postgresql", "PostgreSQL", "redis", "Redis", "docker", "Docker", "aws", "AWS"),
                5d,
                "Software Engineer",
                List.of("Software Engineer"),
                ExperienceLevel.MID,
                List.of("Backend Software Engineer"),
                Set.of("redis"),
                List.of(new MatchInput.LocationView(null, null, null, true)),
                Set.of(EmploymentType.FULL_TIME),
                Set.of(WorkMode.REMOTE),
                130000,
                190000,
                Set.of(),
                Map.of(),
                Map.of()
        );
    }

    private static MatchInput.JobView neutral(String id, Instant postedAt) {
        return job(id, "QA Engineer", "fieldnote", "Fieldnote", "Remote", RemoteStatus.REMOTE, EmploymentType.CONTRACT,
                null, null, null, null, Set.of(), Set.of(), false, postedAt);
    }

    private static MatchInput.JobView job(String id, String title, String companyKey, String company, String location,
                                          RemoteStatus remote, EmploymentType employment, Double min, Double max,
                                          Integer salaryMin, Integer salaryMax, Set<String> required, Set<String> preferred,
                                          boolean expired, Instant postedAt) {
        return new MatchInput.JobView(id, title, companyKey, company, location, remote, employment, null, min, max,
                salaryMin, salaryMax, required, preferred,
                Map.of("java", "Java", "spring boot", "Spring Boot", "postgresql", "PostgreSQL", "kafka", "Kafka",
                        "aws", "AWS", "redis", "Redis", "docker", "Docker", "figma", "Figma", "kubernetes", "Kubernetes"),
                expired, postedAt);
    }
}

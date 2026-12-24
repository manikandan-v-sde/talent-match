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
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecommendationEngineTest {

    @Test
    void ranksASkillMatchAheadOfAnUnrelatedJob() {
        MatchInput.CandidateView candidate = new MatchInput.CandidateView(
                Set.of("java", "spring boot"),
                Map.of("java", "Java", "spring boot", "Spring Boot"),
                5.0,
                "Backend Software Engineer",
                List.of(),
                ExperienceLevel.MID,
                List.of("Backend Software Engineer"),
                Set.of("postgresql"),
                List.of(new MatchInput.LocationView(null, null, null, true)),
                Set.of(EmploymentType.FULL_TIME),
                Set.of(WorkMode.REMOTE),
                100000,
                200000,
                Set.of(),
                Map.of(),
                Map.of()
        );
        MatchInput.JobView backend = job("backend", "Backend Software Engineer", Set.of("java", "spring boot"), false);
        MatchInput.JobView design = job("design", "Product Designer", Set.of("figma"), false);
        MatchInput.JobView expired = job("old", "Backend Software Engineer", Set.of("java"), true);

        List<ScoredMatch> ranked = new RecommendationEngine().rank(candidate, List.of(design, expired, backend),
                new ScoringWeights(0.25, 0.15, 0.20, 0.15, 0.15, 0.10), 10);

        assertEquals("backend", ranked.get(0).jobId());
        assertTrue(ranked.stream().noneMatch(match -> match.jobId().equals("old")));
        assertTrue(ranked.get(0).breakdown().overall() > ranked.get(1).breakdown().overall());
    }

    private static MatchInput.JobView job(String id, String title, Set<String> required, boolean expired) {
        return new MatchInput.JobView(
                id, title, "northwind", "Northwind Labs", "Remote", RemoteStatus.REMOTE,
                EmploymentType.FULL_TIME, ExperienceLevel.MID, 3.0, 6.0, 140000, 180000,
                required, Set.of(), Map.of("java", "Java", "spring boot", "Spring Boot", "figma", "Figma"),
                expired, Instant.parse("2026-12-01T00:00:00Z")
        );
    }
}

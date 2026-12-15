package com.talentmatch.support;

import com.talentmatch.recommendation.MatchInput;
import com.talentmatch.recommendation.RecommendationEngine;
import com.talentmatch.recommendation.ScoringWeights;
import com.talentmatch.resume.ResumeParser;
import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.WorkMode;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;

class PerformanceBenchmarkTest {

    @Test
    void measuresLocalParsingAndRanking() throws Exception {
        ResumeParser parser = new ResumeParser();
        String resume = """
                Alex Rivera
                alex.rivera@example.com
                SUMMARY
                Backend engineer.
                EXPERIENCE
                Software Engineer at Example Corp
                2019 - 2024
                Java, Spring Boot, PostgreSQL, Redis, Docker, AWS
                SKILLS
                Java, Spring Boot, PostgreSQL, Redis, Docker, AWS
                """;
        long parseStart = System.nanoTime();
        for (int i = 0; i < 200; i++) {
            parser.parse(resume);
        }
        double parseMs = (System.nanoTime() - parseStart) / 1_000_000d / 200d;

        RecommendationEngine engine = new RecommendationEngine();
        ScoringWeights weights = new ScoringWeights(0.25, 0.15, 0.20, 0.15, 0.15, 0.10);
        MatchInput.CandidateView candidate = new MatchInput.CandidateView(
                Set.of("java", "spring boot", "postgresql"),
                Map.of(),
                5d,
                "Software Engineer",
                List.of(),
                null,
                List.of("Backend Software Engineer"),
                Set.of(),
                List.of(new MatchInput.LocationView(null, null, null, true)),
                Set.of(EmploymentType.FULL_TIME),
                Set.of(WorkMode.REMOTE),
                null,
                null,
                Set.of(),
                Map.of(),
                Map.of()
        );
        List<MatchInput.JobView> jobs = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            jobs.add(new MatchInput.JobView("job-" + i, i % 2 == 0 ? "Backend Software Engineer" : "Product Designer",
                    "company " + i, "Company " + i, "Remote", RemoteStatus.REMOTE, EmploymentType.FULL_TIME, null,
                    3d, 6d, null, null, Set.of("java", "spring boot"), Set.of("redis"), Map.of(), false, Instant.parse("2026-01-01T00:00:00Z")));
        }
        long rankStart = System.nanoTime();
        int ranked = engine.rank(candidate, jobs, weights, 50).size();
        double rankMs = (System.nanoTime() - rankStart) / 1_000_000d;
        assertFalse(ranked == 0);

        String report = """
                conditions: local unit test, synthetic data, single thread
                resume parses: 200
                mean resume parse ms: %.3f
                jobs ranked: 1000
                recommendation rank ms: %.3f
                results returned: %d
                """.formatted(parseMs, rankMs, ranked);
        Path output = Path.of("target", "benchmark-results.txt");
        Files.createDirectories(output.getParent());
        Files.writeString(output, report);
        System.out.println(report);
    }
}

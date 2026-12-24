package com.talentmatch.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.preferences.EmploymentType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpJobProvidersTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesGreenhouseJobsAndSeparatesPreferredSkills() {
        String json = """
                {"jobs":[{"id":42,"title":"Backend Engineer","content":"<p>Java and Spring Boot</p><p>Preferred qualifications: Redis</p>","location":{"name":"Remote - US"},"updated_at":"2026-12-01T10:00:00Z","absolute_url":"https://example.com/gh/42"}]}
                """;

        RawJob job = HttpJobProviders.parseGreenhouse("example", json, mapper).get(0);

        assertEquals("example:42", job.externalId());
        assertEquals("Backend Engineer", job.title());
        assertTrue(job.requiredSkills().containsAll(java.util.List.of("Java", "Spring Boot")));
        assertEquals(java.util.List.of("Redis"), job.preferredSkills());
        assertEquals(RemoteStatus.REMOTE, job.remoteStatus());
    }

    @Test
    void parsesLeverCommitmentAndPostingTime() {
        String json = """
                [{"id":"lever-7","text":"Java Developer","descriptionPlain":"Java, PostgreSQL. Nice to have Redis.","categories":{"location":"New York","commitment":"Full-time"},"workplaceType":"hybrid","createdAt":1796121600000,"hostedUrl":"https://example.com/lever/7"}]
                """;

        RawJob job = HttpJobProviders.parseLever("company", json, mapper).get(0);

        assertEquals("company:lever-7", job.externalId());
        assertEquals(EmploymentType.FULL_TIME, job.employmentType());
        assertEquals(RemoteStatus.HYBRID, job.remoteStatus());
        assertTrue(job.requiredSkills().containsAll(java.util.List.of("Java", "PostgreSQL")));
        assertEquals(java.util.List.of("Redis"), job.preferredSkills());
        assertEquals(1796121600000L, job.postedAt().toEpochMilli());
    }

    @Test
    void parsesAdzunaWithoutAssumingSalaryCurrency() {
        String json = """
                {"results":[{"id":"adzuna-9","title":"Java Engineer","description":"Java and AWS","company":{"display_name":"Example Co"},"location":{"display_name":"London"},"contract_time":"full_time","salary_min":70000,"salary_max":90000,"created":"2026-12-01T00:00:00Z","redirect_url":"https://example.com/adzuna/9"}]}
                """;

        RawJob job = HttpJobProviders.parseAdzuna(json, mapper).get(0);

        assertEquals("adzuna-9", job.externalId());
        assertEquals(EmploymentType.FULL_TIME, job.employmentType());
        assertEquals(70000, job.salaryMin());
        assertEquals(90000, job.salaryMax());
        assertNull(job.currency());
    }
}

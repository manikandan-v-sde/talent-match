package com.talentmatch.recommendation;

import com.talentmatch.candidate.CandidateData;
import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.security.AccessTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RecommendationPostgresRedisIntegrationTest {

    private static final String JWT_SECRET = "integration-test-jwt-secret-with-more-than-32-bytes";
    private static final String SERVICE_TOKEN = "integration-test-service-token";
    private static final JobCatalogClient.JobItem FIRST_JOB = job("Backend Engineer", List.of("Java"));
    private static final JobCatalogClient.JobItem SECOND_JOB = job("Platform Engineer", List.of("Kubernetes"));

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"));

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("talentmatch.jwt-secret", () -> JWT_SECRET);
        registry.add("talentmatch.service-token", () -> SERVICE_TOKEN);
    }

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @MockitoBean
    private JobCatalogClient jobCatalog;

    @MockitoBean
    private CandidateDataClient candidateData;

    @BeforeEach
    void configureDownstreamClients() {
        when(candidateData.load(any())).thenReturn(
                new CandidateDataClient.CandidateSnapshot(CandidateData.empty(), null));
        when(jobCatalog.activeJobs()).thenReturn(List.of(FIRST_JOB, SECOND_JOB));
        when(jobCatalog.getJob(any())).thenAnswer(invocation -> {
            UUID requested = invocation.getArgument(0);
            return List.of(FIRST_JOB, SECOND_JOB).stream()
                    .filter(job -> job.id().equals(requested))
                    .findFirst()
                    .orElseThrow();
        });
    }

    @Test
    void persistsLifecycleAndEnforcesOwnershipUsingPostgresAndRedis() {
        UserToken user = token();
        HttpHeaders userHeaders = bearer(user.value());

        ResponseEntity<List<RecommendationService.RecommendationResponse>> generated = rest.exchange(
                "/api/recommendations", HttpMethod.POST,
                new HttpEntity<>(Map.of("limit", 10), json(user.value())),
                new ParameterizedTypeReference<>() {});
        assertEquals(HttpStatus.OK, generated.getStatusCode());
        assertNotNull(generated.getBody());
        assertEquals(2, generated.getBody().size());
        assertTrue(generated.getBody().stream()
                .map(RecommendationService.RecommendationResponse::jobId)
                .toList()
                .containsAll(List.of(FIRST_JOB.id(), SECOND_JOB.id())));

        ResponseEntity<List<RecommendationService.RecommendationResponse>> current = rest.exchange(
                "/api/recommendations", HttpMethod.GET, new HttpEntity<>(userHeaders),
                new ParameterizedTypeReference<>() {});
        assertEquals(2, current.getBody().size());

        RecommendationService.RecommendationResponse first = generated.getBody().get(0);
        UUID remainingJobId = generated.getBody().stream()
                .map(RecommendationService.RecommendationResponse::jobId)
                .filter(jobId -> !jobId.equals(first.jobId()))
                .findFirst()
                .orElseThrow();
        ResponseEntity<Map<String, Object>> saved = rest.exchange(
                "/api/saved-jobs", HttpMethod.POST,
                new HttpEntity<>(Map.of("jobId", first.jobId()), json(user.value())),
                new ParameterizedTypeReference<>() {});
        assertEquals(HttpStatus.CREATED, saved.getStatusCode());
        ResponseEntity<List<Map<String, Object>>> savedJobs = rest.exchange(
                "/api/saved-jobs", HttpMethod.GET, new HttpEntity<>(userHeaders),
                new ParameterizedTypeReference<>() {});
        assertEquals(1, savedJobs.getBody().size());

        ResponseEntity<Map<String, Object>> application = rest.exchange(
                "/api/applications", HttpMethod.POST,
                new HttpEntity<>(Map.of("jobId", first.jobId(), "notes", "Integration test"), json(user.value())),
                new ParameterizedTypeReference<>() {});
        assertEquals(HttpStatus.CREATED, application.getStatusCode());
        String applicationId = (String) application.getBody().get("id");
        ResponseEntity<Map<String, Object>> updated = rest.exchange(
                "/api/applications/" + applicationId, HttpMethod.PATCH,
                new HttpEntity<>(Map.of("status", "INTERVIEW"), json(user.value())),
                new ParameterizedTypeReference<>() {});
        assertEquals("INTERVIEW", updated.getBody().get("status"));

        ResponseEntity<Void> dismissed = rest.exchange(
                "/api/feedback/dismiss", HttpMethod.POST,
                new HttpEntity<>(Map.of("jobId", first.jobId()), json(user.value())), Void.class);
        assertEquals(HttpStatus.NO_CONTENT, dismissed.getStatusCode());

        ResponseEntity<List<RecommendationService.RecommendationResponse>> regenerated = rest.exchange(
                "/api/recommendations", HttpMethod.POST,
                new HttpEntity<>(Map.of("limit", 10), json(user.value())),
                new ParameterizedTypeReference<>() {});
        assertEquals(1, regenerated.getBody().size());
        assertEquals(remainingJobId, regenerated.getBody().get(0).jobId());

        UserToken anotherUser = token();
        ResponseEntity<String> hidden = rest.exchange(
                "/api/recommendations/" + regenerated.getBody().get(0).id(), HttpMethod.GET,
                new HttpEntity<>(bearer(anotherUser.value())), String.class);
        assertEquals(HttpStatus.NOT_FOUND, hidden.getStatusCode());

        redisTemplate.opsForValue().set("denylist:" + user.id(), "revoked");
        ResponseEntity<String> revoked = rest.exchange(
                "/api/recommendations", HttpMethod.GET, new HttpEntity<>(userHeaders), String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, revoked.getStatusCode());
    }

    private static UserToken token() {
        UUID userId = UUID.randomUUID();
        String tokenId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        String value = AccessTokens.issue(JWT_SECRET, userId, userId + "@example.com",
                "Integration User", "CANDIDATE", tokenId, now, now.plusSeconds(3600));
        return new UserToken(value, tokenId);
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private static HttpHeaders json(String token) {
        HttpHeaders headers = bearer(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private static JobCatalogClient.JobItem job(String title, List<String> skills) {
        return new JobCatalogClient.JobItem(
                UUID.randomUUID(), title, "Northwind", "Test job", "Remote",
                EmploymentType.FULL_TIME, ExperienceLevel.MID, 2.0, 7.0,
                100000, 180000, "USD", RemoteStatus.REMOTE, Instant.now(),
                null, "https://example.com/apply", skills, List.of()
        );
    }

    private record UserToken(String value, String id) {
    }
}

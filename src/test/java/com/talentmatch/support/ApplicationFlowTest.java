package com.talentmatch.support;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApplicationFlowTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"));

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired
    private TestRestTemplate rest;

    @Test
    void registerParseRecommendAndIsolateUsers() throws Exception {
        String email = "alex-" + System.nanoTime() + "@example.com";
        Map<String, Object> registered = post("/api/auth/register", Map.of(
                "email", email,
                "password", "password123",
                "fullName", "Registered Name"
        ), null, HttpStatus.CREATED);
        String token = (String) registered.get("accessToken");
        assertNotNull(token);

        ResponseEntity<String> anonymous = rest.getForEntity("/api/candidate", String.class);
        assertEquals(HttpStatus.UNAUTHORIZED, anonymous.getStatusCode());

        HttpHeaders userHeaders = bearer(token);
        ResponseEntity<String> forbidden = rest.exchange("/api/admin/ingestion/providers", HttpMethod.GET, new HttpEntity<>(userHeaders), String.class);
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        Path docx = Files.createTempFile("resume", ".docx");
        try (XWPFDocument document = new XWPFDocument()) {
            document.createParagraph().createRun().setText("Alex Rivera");
            document.createParagraph().createRun().setText("alex.rivera@example.com");
            document.createParagraph().createRun().setText("(415) 555-0134");
            document.createParagraph().createRun().setText("SUMMARY");
            document.createParagraph().createRun().setText("Backend engineer focused on Java services.");
            document.createParagraph().createRun().setText("EXPERIENCE");
            document.createParagraph().createRun().setText("Software Engineer at Example Corp");
            document.createParagraph().createRun().setText("2019 - 2024");
            document.createParagraph().createRun().setText("Built services with Java, Spring Boot, PostgreSQL, and Redis.");
            document.createParagraph().createRun().setText("EDUCATION");
            document.createParagraph().createRun().setText("B.S. Computer Science, State University, 2018");
            document.createParagraph().createRun().setText("SKILLS");
            document.createParagraph().createRun().setText("Java, Spring Boot, PostgreSQL, Redis, Docker, AWS");
            document.write(Files.newOutputStream(docx));
        }
        LinkedMultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new FileSystemResource(docx));
        HttpHeaders uploadHeaders = bearer(token);
        uploadHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        ResponseEntity<Map<String, Object>> uploaded = rest.exchange("/api/resumes", HttpMethod.POST, new HttpEntity<>(body, uploadHeaders), new ParameterizedTypeReference<>() {
        });
        assertEquals(HttpStatus.CREATED, uploaded.getStatusCode());
        assertEquals("COMPLETED", uploaded.getBody().get("status"));

        Map<String, Object> profile = exchange("/api/resumes/current/parsed", HttpMethod.GET, null, token);
        assertEquals("Alex Rivera", profile.get("fullName"));
        assertEquals(5.0d, ((Number) profile.get("yearsOfExperience")).doubleValue());

        put("/api/preferences", Map.of(
                "experienceLevel", "MID",
                "employmentTypes", List.of("FULL_TIME"),
                "workModes", List.of("REMOTE"),
                "salaryMin", 130000,
                "salaryMax", 190000,
                "currency", "USD",
                "locations", List.of(Map.of("remoteOk", true)),
                "titles", List.of("Backend Software Engineer"),
                "skills", List.of("Java", "PostgreSQL"),
                "excludedCompanies", List.of()
        ), token);

        List<Map<String, Object>> recommendations = rest.exchange("/api/recommendations", HttpMethod.POST, new HttpEntity<>(bearer(token)), new ParameterizedTypeReference<List<Map<String, Object>>>() {
        }).getBody();
        assertNotNull(recommendations);
        assertFalse(recommendations.isEmpty());
        Map<String, Object> topJob = job(recommendations.get(0));
        assertEquals("Backend Software Engineer", topJob.get("title"));
        assertTrue(recommendations.stream().noneMatch(row -> "Expired Backend Role".equals(job(row).get("title"))));

        Map<String, Object> page = exchange("/api/jobs?query=Expired", HttpMethod.GET, null, token);
        assertEquals(0, ((Number) page.get("totalElements")).intValue());

        String jobId = (String) topJob.get("id");
        ResponseEntity<Map<String, Object>> saved = rest.exchange("/api/saved-jobs", HttpMethod.POST, new HttpEntity<>(Map.of("jobId", jobId), json(token)), new ParameterizedTypeReference<>() {
        });
        assertEquals(HttpStatus.CREATED, saved.getStatusCode());

        ResponseEntity<Map<String, Object>> applied = rest.exchange("/api/applications", HttpMethod.POST, new HttpEntity<>(Map.of("jobId", jobId, "notes", "Submitted"), json(token)), new ParameterizedTypeReference<>() {
        });
        assertEquals(HttpStatus.CREATED, applied.getStatusCode());
        String applicationId = (String) applied.getBody().get("id");
        ResponseEntity<Map<String, Object>> updated = rest.exchange("/api/applications/" + applicationId, HttpMethod.PATCH,
                new HttpEntity<>(Map.of("status", "INTERVIEW"), json(token)), new ParameterizedTypeReference<>() {
                });
        assertEquals("INTERVIEW", updated.getBody().get("status"));

        ResponseEntity<Void> dismissed = rest.exchange("/api/feedback/dismiss", HttpMethod.POST, new HttpEntity<>(Map.of("jobId", jobId), json(token)), Void.class);
        assertEquals(HttpStatus.NO_CONTENT, dismissed.getStatusCode());

        String resumeId = (String) uploaded.getBody().get("id");
        String otherToken = (String) post("/api/auth/register", Map.of(
                "email", "other-" + System.nanoTime() + "@example.com",
                "password", "password123",
                "fullName", "Other Person"
        ), null, HttpStatus.CREATED).get("accessToken");
        ResponseEntity<String> hidden = rest.exchange("/api/resumes/" + resumeId, HttpMethod.GET, new HttpEntity<>(bearer(otherToken)), String.class);
        assertEquals(HttpStatus.NOT_FOUND, hidden.getStatusCode());
    }

    private Map<String, Object> post(String path, Map<String, Object> payload, String token, HttpStatus expected) {
        ResponseEntity<Map<String, Object>> response = rest.exchange(path, HttpMethod.POST, new HttpEntity<>(payload, json(token)), new ParameterizedTypeReference<>() {
        });
        assertEquals(expected, response.getStatusCode());
        return response.getBody();
    }

    private void put(String path, Map<String, Object> payload, String token) {
        ResponseEntity<Map<String, Object>> response = rest.exchange(path, HttpMethod.PUT, new HttpEntity<>(payload, json(token)), new ParameterizedTypeReference<>() {
        });
        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    private Map<String, Object> exchange(String path, HttpMethod method, Map<String, Object> payload, String token) {
        ResponseEntity<Map<String, Object>> response = rest.exchange(path, method, new HttpEntity<>(payload, json(token)), new ParameterizedTypeReference<>() {
        });
        assertEquals(HttpStatus.OK, response.getStatusCode());
        return response.getBody();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> job(Map<String, Object> recommendation) {
        return (Map<String, Object>) recommendation.get("job");
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return headers;
    }

    private static HttpHeaders json(String token) {
        HttpHeaders headers = bearer(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }
}

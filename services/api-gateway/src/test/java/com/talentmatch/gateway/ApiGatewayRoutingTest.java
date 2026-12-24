package com.talentmatch.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.reactive.function.client.WebClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class ApiGatewayRoutingTest {

    private static final String REDIS_PASSWORD = "gateway-test-redis-password";
    private static final WireMockServer downstream = new WireMockServer(options().dynamicPort());

    @Container
    static final GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine")
            .withCommand("redis-server", "--requirepass", REDIS_PASSWORD)
            .withExposedPorts(6379);

    @LocalServerPort
    private int gatewayPort;

    @BeforeAll
    static void startDownstream() {
        downstream.start();
    }

    @AfterAll
    static void stopDownstream() {
        downstream.stop();
    }

    @DynamicPropertySource
    static void downstreamUrl(DynamicPropertyRegistry registry) {
        registry.add("AUTH_SERVICE_URL", downstream::baseUrl);
        registry.add("RESUME_SERVICE_URL", downstream::baseUrl);
        registry.add("JOB_SERVICE_URL", downstream::baseUrl);
        registry.add("RECOMMENDATION_SERVICE_URL", downstream::baseUrl);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> REDIS_PASSWORD);
    }

    @Test
    void forwardsAuthApiPathAndAuthorizationHeader() {
        downstream.stubFor(post(urlEqualTo("/api/auth/login"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"accessToken\":\"test-token\"}")));

        String response = WebClient.create("http://localhost:" + gatewayPort)
                .post()
                .uri("/api/auth/login")
                .header("Authorization", "Bearer caller-token")
                .bodyValue("{\"email\":\"candidate@example.com\"}")
                .retrieve()
                .bodyToMono(String.class)
                .block();

        assertThat(response).contains("test-token");
        downstream.verify(postRequestedFor(urlEqualTo("/api/auth/login"))
                .withHeader("Authorization", equalTo("Bearer caller-token")));
    }

    @Test
    void forwardsJobApiPath() {
        downstream.stubFor(get(urlEqualTo("/api/jobs?page=0"))
                .willReturn(aResponse().withStatus(200).withBody("jobs")));

        String response = WebClient.create("http://localhost:" + gatewayPort)
                .get()
                .uri("/api/jobs?page=0")
                .retrieve()
                .bodyToMono(String.class)
                .block();

        assertThat(response).isEqualTo("jobs");
    }

    @Test
    void forwardsCandidateProfilePathToAuthService() {
        downstream.stubFor(get(urlEqualTo("/api/candidate/profile"))
                .willReturn(aResponse().withStatus(200).withBody("{\"skills\":[]}")));

        String response = WebClient.create("http://localhost:" + gatewayPort)
                .get()
                .uri("/api/candidate/profile")
                .retrieve()
                .bodyToMono(String.class)
                .block();

        assertThat(response).contains("\"skills\":[]");
    }

    @Test
    void forwardsApplicationPathToRecommendationService() {
        downstream.stubFor(post(urlEqualTo("/api/applications"))
                .willReturn(aResponse().withStatus(201).withBody("{\"id\":\"application-id\"}")));

        String response = WebClient.create("http://localhost:" + gatewayPort)
                .post()
                .uri("/api/applications")
                .bodyValue("{\"jobId\":\"job-id\"}")
                .retrieve()
                .bodyToMono(String.class)
                .block();

        assertThat(response).contains("application-id");
    }

    @Test
    void forwardsRecommendationFeedbackAndSavedJobPathsWithAuthorization() {
        downstream.stubFor(post(urlEqualTo("/api/recommendations"))
                .willReturn(aResponse().withStatus(200).withBody("[]")));
        downstream.stubFor(post(urlEqualTo("/api/feedback/dismiss"))
                .willReturn(aResponse().withStatus(204)));
        downstream.stubFor(get(urlEqualTo("/api/saved-jobs"))
                .willReturn(aResponse().withStatus(200).withBody("[]")));
        WebClient client = WebClient.create("http://localhost:" + gatewayPort);

        String recommendations = client.post()
                .uri("/api/recommendations")
                .header("Authorization", "Bearer caller-token")
                .bodyValue("{\"limit\":5}")
                .retrieve()
                .bodyToMono(String.class)
                .block();
        client.post()
                .uri("/api/feedback/dismiss")
                .header("Authorization", "Bearer caller-token")
                .bodyValue("{\"jobId\":\"job-id\"}")
                .retrieve()
                .toBodilessEntity()
                .block();
        String savedJobs = client.get()
                .uri("/api/saved-jobs")
                .header("Authorization", "Bearer caller-token")
                .retrieve()
                .bodyToMono(String.class)
                .block();

        assertThat(recommendations).isEqualTo("[]");
        assertThat(savedJobs).isEqualTo("[]");
        downstream.verify(postRequestedFor(urlEqualTo("/api/recommendations"))
                .withHeader("Authorization", equalTo("Bearer caller-token")));
        downstream.verify(postRequestedFor(urlEqualTo("/api/feedback/dismiss"))
                .withHeader("Authorization", equalTo("Bearer caller-token")));
        downstream.verify(getRequestedFor(urlEqualTo("/api/saved-jobs"))
                .withHeader("Authorization", equalTo("Bearer caller-token")));
    }
}

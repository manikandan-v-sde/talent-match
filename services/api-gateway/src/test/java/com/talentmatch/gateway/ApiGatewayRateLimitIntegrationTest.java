package com.talentmatch.gateway;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayRateLimitIntegrationTest {

    private static final String REDIS_PASSWORD = "gateway-test-redis-password";
    private static final WireMockServer downstream = new WireMockServer(options().dynamicPort());

    @Container
    static final GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine")
            .withCommand("redis-server", "--requirepass", REDIS_PASSWORD)
            .withExposedPorts(6379);

    @LocalServerPort
    private int gatewayPort;

    @Value("${GATEWAY_RATE_LIMIT_REPLENISH_RATE}")
    private int replenishRate;

    @BeforeAll
    static void startDownstream() {
        downstream.start();
    }

    @AfterAll
    static void stopDownstream() {
        downstream.stop();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("AUTH_SERVICE_URL", downstream::baseUrl);
        registry.add("RESUME_SERVICE_URL", downstream::baseUrl);
        registry.add("JOB_SERVICE_URL", downstream::baseUrl);
        registry.add("RECOMMENDATION_SERVICE_URL", downstream::baseUrl);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> REDIS_PASSWORD);
        registry.add("GATEWAY_RATE_LIMIT_REPLENISH_RATE", () -> "1");
        registry.add("GATEWAY_RATE_LIMIT_BURST_CAPACITY", () -> "1");
    }

    @Test
    void rejectsRequestsBeyondTheConfiguredBurst() {
        downstream.stubFor(get(urlEqualTo("/api/jobs?page=0"))
                .willReturn(aResponse().withStatus(200).withBody("jobs")));

        WebClient client = WebClient.create("http://localhost:" + gatewayPort);
        var statuses = Flux.range(0, 10)
                .flatMap(index -> client.get()
                        .uri("/api/jobs?page=0")
                        .header("X-Forwarded-For", "198.51.100." + index)
                        .exchangeToMono(response -> reactor.core.publisher.Mono.just(
                                response.statusCode().value())))
                .collectList()
                .block();

        assertThat(replenishRate).isEqualTo(1);
        assertThat(statuses).contains(200, 429);
    }
}

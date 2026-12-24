package com.talentmatch.recommendation;

import com.talentmatch.security.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class JobCatalogClientTest {

    @Test
    void fetchesJobDetailsWithServiceToken() {
        UUID jobId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder().baseUrl("http://jobs");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://jobs/api/jobs/" + jobId))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Service-Token", "service-secret"))
                .andRespond(withSuccess("""
                        {"id":"%s","title":"Backend Engineer","company":"Northwind"}
                        """.formatted(jobId), MediaType.APPLICATION_JSON));
        JobCatalogClient client = new JobCatalogClient(builder.build(), "service-secret");

        JobCatalogClient.JobItem job = client.getJob(jobId);

        assertEquals(jobId, job.id());
        assertEquals("Backend Engineer", job.title());
        server.verify();
    }

    @Test
    void mapsMissingJobToNotFound() {
        UUID jobId = UUID.randomUUID();
        RestClient.Builder builder = RestClient.builder().baseUrl("http://jobs");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://jobs/api/jobs/" + jobId))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        JobCatalogClient client = new JobCatalogClient(builder.build(), "service-secret");

        ApiException error = assertThrows(ApiException.class, () -> client.getJob(jobId));

        assertEquals(404, error.status());
        server.verify();
    }
}

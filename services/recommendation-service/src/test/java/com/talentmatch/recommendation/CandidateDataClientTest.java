package com.talentmatch.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.candidate.CandidateData;
import com.talentmatch.resume.ParsedResume;
import com.talentmatch.security.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CandidateDataClientTest {

    @Test
    void loadsSavedCandidateDataAndAllowsNoCompletedResume() throws Exception {
        UUID userId = UUID.randomUUID();
        ObjectMapper mapper = new ObjectMapper();
        RestClient.Builder authBuilder = RestClient.builder().baseUrl("http://auth");
        RestClient.Builder resumeBuilder = RestClient.builder().baseUrl("http://resume");
        MockRestServiceServer authServer = MockRestServiceServer.bindTo(authBuilder).build();
        MockRestServiceServer resumeServer = MockRestServiceServer.bindTo(resumeBuilder).build();
        authServer.expect(requestTo("http://auth/internal/users/" + userId + "/candidate-data"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Service-Token", "service-secret"))
                .andRespond(withSuccess(mapper.writeValueAsString(CandidateData.empty()), MediaType.APPLICATION_JSON));
        resumeServer.expect(requestTo("http://resume/internal/users/" + userId + "/latest-parsed-resume"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Service-Token", "service-secret"))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        CandidateDataClient client = new CandidateDataClient(
                authBuilder.build(), resumeBuilder.build(), "service-secret"
        );
        CandidateDataClient.CandidateSnapshot result = client.load(userId);

        assertEquals(CandidateData.empty(), result.candidate());
        assertNull(result.parsedResume());
        authServer.verify();
        resumeServer.verify();
    }

    @Test
    void reportsUnavailableCandidateServiceInsteadOfReturningEmptyProfile() {
        RestClient.Builder authBuilder = RestClient.builder().baseUrl("http://auth");
        RestClient.Builder resumeBuilder = RestClient.builder().baseUrl("http://resume");
        MockRestServiceServer authServer = MockRestServiceServer.bindTo(authBuilder).build();
        MockRestServiceServer.bindTo(resumeBuilder).build();
        UUID userId = UUID.randomUUID();
        authServer.expect(requestTo("http://auth/internal/users/" + userId + "/candidate-data"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        CandidateDataClient client = new CandidateDataClient(
                authBuilder.build(), resumeBuilder.build(), "service-secret"
        );

        ApiException error = assertThrows(ApiException.class, () -> client.load(userId));

        assertEquals(503, error.status());
        authServer.verify();
    }
}

package com.talentmatch.recommendation;

import com.talentmatch.candidate.CandidateData;
import com.talentmatch.resume.ParsedResume;
import com.talentmatch.security.ApiException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

@Component
class CandidateDataClient {

    private final RestClient authService;
    private final RestClient resumeService;
    private final String serviceToken;

    CandidateDataClient(@Qualifier("authServiceClient") RestClient authService,
                        @Qualifier("resumeServiceClient") RestClient resumeService,
                        @Value("${talentmatch.service-token:}") String serviceToken) {
        this.authService = authService;
        this.resumeService = resumeService;
        this.serviceToken = serviceToken == null ? "" : serviceToken;
    }

    CandidateSnapshot load(UUID userId) {
        if (serviceToken.isBlank()) {
            throw new IllegalStateException("SERVICE_TOKEN must be configured for recommendation-service");
        }
        CandidateData candidate;
        try {
            candidate = authService.get()
                    .uri("/internal/users/{userId}/candidate-data", userId)
                    .header("X-Service-Token", serviceToken)
                    .retrieve()
                    .body(CandidateData.class);
        } catch (RestClientException ex) {
            throw ApiException.unavailable("Candidate profile service is unavailable");
        }
        ParsedResume parsedResume;
        try {
            parsedResume = resumeService.get()
                    .uri("/internal/users/{userId}/latest-parsed-resume", userId)
                    .header("X-Service-Token", serviceToken)
                    .retrieve()
                    .body(ParsedResume.class);
        } catch (RestClientException ex) {
            throw ApiException.unavailable("Resume service is unavailable");
        }
        if (candidate == null) {
            throw ApiException.unavailable("Candidate profile service returned an empty response");
        }
        return new CandidateSnapshot(candidate, parsedResume);
    }

    record CandidateSnapshot(CandidateData candidate, ParsedResume parsedResume) {
    }
}

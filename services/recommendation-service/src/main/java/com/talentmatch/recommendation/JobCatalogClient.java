package com.talentmatch.recommendation;

import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.security.ApiException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class JobCatalogClient {

    private static final ParameterizedTypeReference<JobPage> PAGE_TYPE = new ParameterizedTypeReference<>() {};
    private final RestClient restClient;
    private final String serviceToken;

    public JobCatalogClient(@Qualifier("jobServiceClient") RestClient jobServiceClient,
                            @Value("${talentmatch.service-token:}") String serviceToken) {
        this.restClient = jobServiceClient;
        this.serviceToken = serviceToken == null ? "" : serviceToken;
    }

    public List<JobItem> activeJobs() {
        requireServiceToken();
        try {
            JobPage page = restClient.get()
                    .uri("/api/jobs?page=0&size=100&sort=postedAt,desc")
                    .header("X-Service-Token", serviceToken)
                    .retrieve()
                    .body(PAGE_TYPE);
            return page == null || page.content() == null ? List.of() : List.copyOf(page.content());
        } catch (RestClientException ex) {
            throw ApiException.unavailable("Job discovery service is unavailable");
        }
    }

    public JobItem getJob(UUID jobId) {
        requireServiceToken();
        try {
            JobItem job = restClient.get()
                    .uri("/api/jobs/{jobId}", jobId)
                    .header("X-Service-Token", serviceToken)
                    .retrieve()
                    .body(JobItem.class);
            if (job == null) {
                throw new IllegalStateException("Job discovery service returned an empty job response");
            }
            return job;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw ApiException.notFound("Job was not found");
            }
            throw ApiException.unavailable("Job discovery service is unavailable");
        } catch (RestClientException ex) {
            throw ApiException.unavailable("Job discovery service is unavailable");
        }
    }

    private void requireServiceToken() {
        if (serviceToken.isBlank()) {
            throw new IllegalStateException("SERVICE_TOKEN must be configured for recommendation-service");
        }
    }

    public record JobPage(List<JobItem> content) {
    }

    public record JobItem(
            UUID id,
            String title,
            String company,
            String description,
            String location,
            EmploymentType employmentType,
            ExperienceLevel experienceLevel,
            Double minYears,
            Double maxYears,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            RemoteStatus remoteStatus,
            Instant postedAt,
            Instant expiresAt,
            String applicationUrl,
            List<String> requiredSkills,
            List<String> preferredSkills
    ) {
    }
}

package com.talentmatch.recommendation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
class RecommendationConfig {

    @Bean
    RestClient jobServiceClient(RestClient.Builder builder,
                                @Value("${talentmatch.job-service-url}") String jobServiceUrl) {
        return builder.baseUrl(jobServiceUrl).build();
    }

    @Bean
    RestClient authServiceClient(RestClient.Builder builder,
                                 @Value("${talentmatch.auth-service-url}") String authServiceUrl) {
        return builder.baseUrl(authServiceUrl).build();
    }

    @Bean
    RestClient resumeServiceClient(RestClient.Builder builder,
                                   @Value("${talentmatch.resume-service-url}") String resumeServiceUrl) {
        return builder.baseUrl(resumeServiceUrl).build();
    }
}

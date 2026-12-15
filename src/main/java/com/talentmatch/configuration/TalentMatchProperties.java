package com.talentmatch.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "talentmatch")
public record TalentMatchProperties(
        Jwt jwt,
        Resume resume,
        Ingestion ingestion,
        Recommendation recommendation,
        RateLimit rateLimit,
        Providers providers,
        Admin admin
) {
    public record Jwt(String secret, Duration accessTtl, Duration refreshTtl) {
    }

    public record Resume(String storageDir, long maxBytes, int maxPdfPages, int maxDocxParagraphs, boolean async) {
    }

    public record Ingestion(boolean scheduled, String cron, boolean sampleOnStartup, boolean async, int retryAttempts, Duration retryInitialDelay) {
    }

    public record Recommendation(int resultLimit, Duration cacheTtl, Weights weights) {
    }

    public record Weights(
            double requiredSkills,
            double preferredSkills,
            double title,
            double experience,
            double location,
            double preferences
    ) {
        public Weights {
            double sum = requiredSkills + preferredSkills + title + experience + location + preferences;
            if (Math.abs(sum - 1.0d) > 0.001d) {
                throw new IllegalArgumentException("Recommendation weights must sum to 1.0 but sum to " + sum);
            }
        }
    }

    public record RateLimit(int authPerMinute, int apiPerMinute) {
    }

    public record Providers(Sample sample, Greenhouse greenhouse, Lever lever, Adzuna adzuna) {
    }

    public record Sample(boolean enabled) {
    }

    public record Greenhouse(String boards) {
    }

    public record Lever(String companies) {
    }

    public record Adzuna(String appId, String appKey, String country, String what, String where) {
    }

    public record Admin(String email, String password) {
    }
}

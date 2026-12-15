package com.talentmatch.jobsource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.configuration.TalentMatchProperties;
import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Public, documented JSON APIs only. Each provider stays disabled until its configuration is present.
 * These clients do not crawl HTML, solve CAPTCHAs, or bypass access controls.
 */
public final class HttpJobProviders {

    private HttpJobProviders() {
    }

    @Component
    public static class GreenhouseJobProvider implements JobSourceProvider {
        private static final Logger log = LoggerFactory.getLogger(GreenhouseJobProvider.class);
        private final TalentMatchProperties properties;
        private final RestClient restClient;
        private final ObjectMapper objectMapper;

        public GreenhouseJobProvider(TalentMatchProperties properties, RestClient restClient, ObjectMapper objectMapper) {
            this.properties = properties;
            this.restClient = restClient;
            this.objectMapper = objectMapper;
        }

        @Override
        public String code() {
            return "GREENHOUSE";
        }

        @Override
        public boolean enabled() {
            return !boards().isEmpty();
        }

        @Override
        public boolean fullSnapshot() {
            return true;
        }

        @Override
        public List<RawJob> fetch() {
            List<RawJob> jobs = new ArrayList<>();
            for (String board : boards()) {
                String body = restClient.get()
                        .uri("https://boards-api.greenhouse.io/v1/boards/{board}/jobs?content=true", board)
                        .retrieve()
                        .body(String.class);
                jobs.addAll(parse(board, body));
                if (jobs.size() >= 100) {
                    log.info("Greenhouse fetch truncated at 100 jobs");
                    return List.copyOf(jobs.subList(0, 100));
                }
            }
            return List.copyOf(jobs);
        }

        private List<RawJob> parse(String board, String body) {
            try {
                JsonNode root = objectMapper.readTree(body == null ? "{}" : body);
                List<RawJob> jobs = new ArrayList<>();
                for (JsonNode node : root.path("jobs")) {
                    String description = JobTextSkills.plainText(node.path("content").asText(""));
                    JobTextSkills.Split skills = JobTextSkills.split(description);
                    String location = node.path("location").path("name").asText("");
                    jobs.add(new RawJob(
                            board + ":" + node.path("id").asText(),
                            node.path("title").asText(""),
                            board,
                            description,
                            skills.requiredList(),
                            skills.preferredList(),
                            location,
                            EmploymentType.UNKNOWN,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            remote(location),
                            parseInstant(node.path("updated_at").asText(null)),
                            null,
                            node.path("absolute_url").asText(null)
                    ));
                }
                return jobs;
            } catch (Exception ex) {
                throw new IllegalStateException("Greenhouse response could not be parsed for " + board, ex);
            }
        }

        private List<String> boards() {
            return split(properties.providers().greenhouse().boards());
        }
    }

    @Component
    public static class LeverJobProvider implements JobSourceProvider {
        private static final Logger log = LoggerFactory.getLogger(LeverJobProvider.class);
        private final TalentMatchProperties properties;
        private final RestClient restClient;
        private final ObjectMapper objectMapper;

        public LeverJobProvider(TalentMatchProperties properties, RestClient restClient, ObjectMapper objectMapper) {
            this.properties = properties;
            this.restClient = restClient;
            this.objectMapper = objectMapper;
        }

        @Override
        public String code() {
            return "LEVER";
        }

        @Override
        public boolean enabled() {
            return !companies().isEmpty();
        }

        @Override
        public boolean fullSnapshot() {
            return true;
        }

        @Override
        public List<RawJob> fetch() {
            List<RawJob> jobs = new ArrayList<>();
            for (String company : companies()) {
                String body = restClient.get()
                        .uri("https://api.lever.co/v0/postings/{company}?mode=json", company)
                        .retrieve()
                        .body(String.class);
                jobs.addAll(parse(company, body));
                if (jobs.size() >= 100) {
                    log.info("Lever fetch truncated at 100 jobs");
                    return List.copyOf(jobs.subList(0, 100));
                }
            }
            return List.copyOf(jobs);
        }

        private List<RawJob> parse(String company, String body) {
            try {
                JsonNode root = objectMapper.readTree(body == null ? "[]" : body);
                List<RawJob> jobs = new ArrayList<>();
                for (JsonNode node : root) {
                    String description = node.path("descriptionPlain").asText("");
                    JobTextSkills.Split skills = JobTextSkills.split(description);
                    String location = node.path("categories").path("location").asText("");
                    String commitment = node.path("categories").path("commitment").asText("");
                    jobs.add(new RawJob(
                            company + ":" + node.path("id").asText(),
                            node.path("text").asText(""),
                            company,
                            description,
                            skills.requiredList(),
                            skills.preferredList(),
                            location,
                            employment(commitment),
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            remote(location + " " + node.path("workplaceType").asText("")),
                            millis(node.path("createdAt").asLong(0)),
                            null,
                            node.path("hostedUrl").asText(null)
                    ));
                }
                return jobs;
            } catch (Exception ex) {
                throw new IllegalStateException("Lever response could not be parsed for " + company, ex);
            }
        }

        private List<String> companies() {
            return split(properties.providers().lever().companies());
        }
    }

    @Component
    public static class AdzunaJobProvider implements JobSourceProvider {
        private final TalentMatchProperties properties;
        private final RestClient restClient;
        private final ObjectMapper objectMapper;

        public AdzunaJobProvider(TalentMatchProperties properties, RestClient restClient, ObjectMapper objectMapper) {
            this.properties = properties;
            this.restClient = restClient;
            this.objectMapper = objectMapper;
        }

        @Override
        public String code() {
            return "ADZUNA";
        }

        @Override
        public boolean enabled() {
            TalentMatchProperties.Adzuna adzuna = properties.providers().adzuna();
            return adzuna.appId() != null && !adzuna.appId().isBlank() && adzuna.appKey() != null && !adzuna.appKey().isBlank();
        }

        @Override
        public boolean fullSnapshot() {
            return false;
        }

        @Override
        public List<RawJob> fetch() {
            TalentMatchProperties.Adzuna adzuna = properties.providers().adzuna();
            String body = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .scheme("https")
                            .host("api.adzuna.com")
                            .path("/v1/api/jobs/{country}/search/1")
                            .queryParam("app_id", adzuna.appId())
                            .queryParam("app_key", adzuna.appKey())
                            .queryParam("results_per_page", 50)
                            .queryParam("what", adzuna.what() == null ? "" : adzuna.what())
                            .queryParam("where", adzuna.where() == null ? "" : adzuna.where())
                            .build(adzuna.country() == null || adzuna.country().isBlank() ? "us" : adzuna.country()))
                    .retrieve()
                    .body(String.class);
            return parse(body);
        }

        private List<RawJob> parse(String body) {
            try {
                JsonNode root = objectMapper.readTree(body == null ? "{}" : body);
                List<RawJob> jobs = new ArrayList<>();
                for (JsonNode node : root.path("results")) {
                    String description = JobTextSkills.plainText(node.path("description").asText(""));
                    JobTextSkills.Split skills = JobTextSkills.split(description);
                    String location = node.path("location").path("display_name").asText("");
                    jobs.add(new RawJob(
                            node.path("id").asText(),
                            node.path("title").asText(""),
                            node.path("company").path("display_name").asText(""),
                            description,
                            skills.requiredList(),
                            skills.preferredList(),
                            location,
                            employment(node.path("contract_time").asText("")),
                            null,
                            null,
                            null,
                            node.path("salary_min").isNumber() ? node.path("salary_min").asInt() : null,
                            node.path("salary_max").isNumber() ? node.path("salary_max").asInt() : null,
                            "USD",
                            remote(location + " " + description),
                            parseInstant(node.path("created").asText(null)),
                            null,
                            node.path("redirect_url").asText(null)
                    ));
                }
                return List.copyOf(jobs);
            } catch (Exception ex) {
                throw new IllegalStateException("Adzuna response could not be parsed", ex);
            }
        }
    }

    private static List<String> split(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                values.add(trimmed);
            }
        }
        return List.copyOf(values);
    }

    private static RemoteStatus remote(String text) {
        String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (lower.contains("remote")) {
            return RemoteStatus.REMOTE;
        }
        if (lower.contains("hybrid")) {
            return RemoteStatus.HYBRID;
        }
        if (lower.isBlank()) {
            return RemoteStatus.UNKNOWN;
        }
        return RemoteStatus.ONSITE;
    }

    private static EmploymentType employment(String raw) {
        String value = raw == null ? "" : raw.toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (value.contains("intern")) {
            return EmploymentType.INTERNSHIP;
        }
        if (value.contains("part")) {
            return EmploymentType.PART_TIME;
        }
        if (value.contains("contract")) {
            return EmploymentType.CONTRACT;
        }
        if (value.contains("full")) {
            return EmploymentType.FULL_TIME;
        }
        return EmploymentType.UNKNOWN;
    }

    private static Instant parseInstant(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(raw);
        } catch (Exception ex) {
            return null;
        }
    }

    private static Instant millis(long value) {
        return value <= 0 ? null : Instant.ofEpochMilli(value);
    }
}

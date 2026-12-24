package com.talentmatch.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.common.retry.RetryExecutor;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class HttpJobProviders {

    private static final Duration RETRY_DELAY = Duration.ofMillis(200);
    private static final int RETRIES = 3;

    private HttpJobProviders() {
    }

    @Component
    static class Greenhouse implements JobSourceProvider {
        private final String boards;
        private final RestClient rest;
        private final ObjectMapper mapper;

        Greenhouse(@Value("${talentmatch.providers.greenhouse.boards:}") String boards,
                   RestClient jobProviderRestClient, ObjectMapper mapper) {
            this.boards = boards;
            this.rest = jobProviderRestClient;
            this.mapper = mapper;
        }

        @Override public String code() { return "GREENHOUSE"; }
        @Override public boolean enabled() { return !split(boards).isEmpty(); }
        @Override public boolean fullSnapshot() { return true; }

        @Override
        public List<RawJob> fetch() {
            List<RawJob> jobs = new ArrayList<>();
            for (String board : split(boards)) {
                String body = RetryExecutor.execute(RETRIES, RETRY_DELAY, () -> rest.get()
                        .uri("https://boards-api.greenhouse.io/v1/boards/{board}/jobs?content=true", board)
                        .retrieve().body(String.class));
                jobs.addAll(parseGreenhouse(board, body, mapper));
            }
            return List.copyOf(jobs);
        }
    }

    @Component
    static class Lever implements JobSourceProvider {
        private final String companies;
        private final RestClient rest;
        private final ObjectMapper mapper;

        Lever(@Value("${talentmatch.providers.lever.companies:}") String companies,
              RestClient jobProviderRestClient, ObjectMapper mapper) {
            this.companies = companies;
            this.rest = jobProviderRestClient;
            this.mapper = mapper;
        }

        @Override public String code() { return "LEVER"; }
        @Override public boolean enabled() { return !split(companies).isEmpty(); }
        @Override public boolean fullSnapshot() { return true; }

        @Override
        public List<RawJob> fetch() {
            List<RawJob> jobs = new ArrayList<>();
            for (String company : split(companies)) {
                String body = RetryExecutor.execute(RETRIES, RETRY_DELAY, () -> rest.get()
                        .uri("https://api.lever.co/v0/postings/{company}?mode=json", company)
                        .retrieve().body(String.class));
                jobs.addAll(parseLever(company, body, mapper));
            }
            return List.copyOf(jobs);
        }
    }

    @Component
    static class Adzuna implements JobSourceProvider {
        private final String appId;
        private final String appKey;
        private final String country;
        private final String what;
        private final String where;
        private final RestClient rest;
        private final ObjectMapper mapper;

        Adzuna(@Value("${talentmatch.providers.adzuna.app-id:}") String appId,
               @Value("${talentmatch.providers.adzuna.app-key:}") String appKey,
               @Value("${talentmatch.providers.adzuna.country:us}") String country,
               @Value("${talentmatch.providers.adzuna.what:software engineer}") String what,
               @Value("${talentmatch.providers.adzuna.where:}") String where,
               RestClient jobProviderRestClient, ObjectMapper mapper) {
            this.appId = appId;
            this.appKey = appKey;
            this.country = country;
            this.what = what;
            this.where = where;
            this.rest = jobProviderRestClient;
            this.mapper = mapper;
        }

        @Override public String code() { return "ADZUNA"; }
        @Override public boolean enabled() { return !blank(appId) && !blank(appKey); }
        @Override public boolean fullSnapshot() { return false; }

        @Override
        public List<RawJob> fetch() {
            if (!enabled()) {
                return List.of();
            }
            String body = RetryExecutor.execute(RETRIES, RETRY_DELAY, () -> rest.get()
                    .uri(uri -> uri.scheme("https").host("api.adzuna.com")
                            .path("/v1/api/jobs/{country}/search/1")
                            .queryParam("app_id", appId)
                            .queryParam("app_key", appKey)
                            .queryParam("results_per_page", 50)
                            .queryParam("what", what)
                            .queryParam("where", where)
                            .build(blank(country) ? "us" : country))
                    .retrieve().body(String.class));
            return parseAdzuna(body, mapper);
        }
    }

    static List<RawJob> parseGreenhouse(String board, String body, ObjectMapper mapper) {
        try {
            JsonNode root = mapper.readTree(body == null ? "{}" : body);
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
                        skills.required(),
                        skills.preferred(),
                        location,
                        EmploymentType.UNKNOWN,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        remote(location),
                        instant(node.path("updated_at").asText(null)),
                        null,
                        node.path("absolute_url").asText(null)
                ));
            }
            return List.copyOf(jobs);
        } catch (Exception ex) {
            throw new IllegalStateException("Greenhouse response could not be parsed for " + board, ex);
        }
    }

    static List<RawJob> parseLever(String company, String body, ObjectMapper mapper) {
        try {
            JsonNode root = mapper.readTree(body == null ? "[]" : body);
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
                        skills.required(),
                        skills.preferred(),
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
            return List.copyOf(jobs);
        } catch (Exception ex) {
            throw new IllegalStateException("Lever response could not be parsed for " + company, ex);
        }
    }

    static List<RawJob> parseAdzuna(String body, ObjectMapper mapper) {
        try {
            JsonNode root = mapper.readTree(body == null ? "{}" : body);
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
                        skills.required(),
                        skills.preferred(),
                        location,
                        employment(node.path("contract_time").asText("")),
                        null,
                        null,
                        null,
                        node.path("salary_min").isNumber() ? node.path("salary_min").asInt() : null,
                        node.path("salary_max").isNumber() ? node.path("salary_max").asInt() : null,
                        null,
                        remote(location + " " + description),
                        instant(node.path("created").asText(null)),
                        null,
                        node.path("redirect_url").asText(null)
                ));
            }
            return List.copyOf(jobs);
        } catch (Exception ex) {
            throw new IllegalStateException("Adzuna response could not be parsed", ex);
        }
    }

    private static List<String> split(String raw) {
        if (blank(raw)) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (String part : raw.split(",")) {
            String value = part.trim();
            if (!value.isEmpty()) {
                values.add(value);
            }
        }
        return List.copyOf(values);
    }

    private static RemoteStatus remote(String text) {
        String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (lower.contains("remote")) return RemoteStatus.REMOTE;
        if (lower.contains("hybrid")) return RemoteStatus.HYBRID;
        if (lower.isBlank()) return RemoteStatus.UNKNOWN;
        return RemoteStatus.ONSITE;
    }

    private static EmploymentType employment(String raw) {
        String value = raw == null ? "" : raw.toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (value.contains("intern")) return EmploymentType.INTERNSHIP;
        if (value.contains("part")) return EmploymentType.PART_TIME;
        if (value.contains("contract")) return EmploymentType.CONTRACT;
        if (value.contains("full")) return EmploymentType.FULL_TIME;
        return EmploymentType.UNKNOWN;
    }

    private static Instant instant(String value) {
        if (blank(value)) return null;
        try {
            return Instant.parse(value);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static Instant millis(long value) {
        return value <= 0 ? null : Instant.ofEpochMilli(value);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}

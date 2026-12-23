package com.talentmatch.job;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.security.ApiException;
import com.talentmatch.security.JsonColumn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class JobService {

    private static final Logger log = LoggerFactory.getLogger(JobService.class);
    private final JobRepository jobs;
    private final List<JobSourceProvider> providers;
    private final TransactionTemplate transactions;

    public JobService(JobRepository jobs, List<JobSourceProvider> providers,
                      PlatformTransactionManager transactionManager) {
        this.jobs = jobs;
        this.providers = providers;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public RefreshResponse refreshSample() {
        JobSourceProvider sample = providers.stream()
                .filter(provider -> "SAMPLE".equals(provider.code()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Sample job provider is not configured"));
        ProviderRefreshResponse result = refreshProvider(sample);
        if (!"SUCCEEDED".equals(result.status())) {
            throw new IllegalStateException("Sample job refresh failed: " + result.errorMessage());
        }
        return new RefreshResponse(result.inserted(), result.updated(), result.duplicates());
    }

    public List<ProviderRefreshResponse> refreshEnabledProviders() {
        return providers.stream()
                .filter(JobSourceProvider::enabled)
                .map(this::refreshProvider)
                .toList();
    }

    private ProviderRefreshResponse refreshProvider(JobSourceProvider provider) {
        try {
            List<RawJob> fetched = provider.fetch();
            RefreshResponse counts = transactions.execute(status -> persist(provider, fetched));
            return new ProviderRefreshResponse(provider.code(), "SUCCEEDED", counts.inserted(),
                    counts.updated(), counts.duplicates(), null);
        } catch (RuntimeException ex) {
            String message = "Provider refresh failed (" + ex.getClass().getSimpleName() + ")";
            log.error("Job provider {} refresh failed ({})", provider.code(), ex.getClass().getSimpleName());
            return new ProviderRefreshResponse(provider.code(), "FAILED", 0, 0, 0,
                    TextNormalizer.clip(message, 500));
        }
    }

    private RefreshResponse persist(JobSourceProvider provider, List<RawJob> fetched) {
        int inserted = 0;
        int updated = 0;
        int duplicates = 0;
        Set<String> seen = new HashSet<>();
        for (RawJob raw : fetched) {
            if (raw.externalId() == null || raw.externalId().isBlank() || raw.title() == null || raw.title().isBlank()) {
                duplicates++;
                continue;
            }
            Optional<JobEntity> existing = jobs.findBySourceCodeAndExternalId(provider.code(), raw.externalId());
            String url = JobFingerprint.urlKey(raw.applicationUrl());
            if (existing.isEmpty() && !url.isBlank()) {
                existing = jobs.findByNormalizedUrl(url);
            }
            String hash = fingerprint(raw);
            if (existing.isEmpty() && JobFingerprint.complete(raw.company(), raw.title(), raw.location())) {
                existing = jobs.findFirstByContentHashOrderByCreatedAtAsc(hash);
            }
            if (existing.isPresent()) {
                if (existing.get().getExternalId().equals(raw.externalId())) {
                    existing.get().touch(provider.code(), raw, url, hash,
                            JsonColumn.write(normalize(raw.requiredSkills())),
                            JsonColumn.write(normalize(raw.preferredSkills())));
                    updated++;
                } else {
                    duplicates++;
                }
                seen.add(raw.externalId());
                continue;
            }
            JobEntity created = JobEntity.create();
            created.touch(provider.code(), raw, url, hash,
                    JsonColumn.write(normalize(raw.requiredSkills())),
                    JsonColumn.write(normalize(raw.preferredSkills())));
            jobs.save(created);
            inserted++;
            seen.add(raw.externalId());
        }
        if (provider.fullSnapshot()) {
            for (JobEntity existing : jobs.findAllBySourceCodeAndStatus(provider.code(), "ACTIVE")) {
                if (!seen.contains(existing.getExternalId())) {
                    existing.expire();
                }
            }
        }
        return new RefreshResponse(inserted, updated, duplicates);
    }

    public Page<JobResponse> search(String query, String location, Pageable pageable) {
        return jobs.search(blank(query), blank(location), pageable).map(this::toResponse);
    }

    public JobResponse get(UUID id) {
        JobEntity job = jobs.findById(id).orElseThrow(() -> ApiException.notFound("Job was not found"));
        if (!"ACTIVE".equals(job.getStatus())) {
            throw ApiException.notFound("Job was not found");
        }
        return toResponse(job);
    }

    private JobResponse toResponse(JobEntity job) {
        List<String> required = JsonColumn.read(job.getRequiredSkillsJson(),
                new TypeReference<List<String>>() {});
        List<String> preferred = JsonColumn.read(job.getPreferredSkillsJson(),
                new TypeReference<List<String>>() {});
        return new JobResponse(
                job.getId(), job.getSourceCode(), job.getExternalId(), job.getTitle(),
                job.getCompany(), job.getDescription(), job.getLocation(),
                job.getEmploymentType(), job.getExperienceLevel(), job.getMinYears(),
                job.getMaxYears(), job.getSalaryMin(), job.getSalaryMax(),
                job.getSalaryCurrency(), job.getRemoteStatus(), job.getPostedAt(),
                job.getExpiresAt(), job.getApplicationUrl(), required, preferred
        );
    }

    private static String fingerprint(RawJob raw) {
        return JobFingerprint.hash(raw.company(), raw.title(), raw.location());
    }

    private static List<String> normalize(List<String> skills) {
        if (skills == null) {
            return List.of();
        }
        java.util.LinkedHashMap<String, String> labels = new java.util.LinkedHashMap<>();
        for (String skill : skills) {
            String key = TextNormalizer.skillKey(skill);
            if (!key.isBlank()) {
                labels.putIfAbsent(key, skill.trim());
            }
        }
        return List.copyOf(labels.values());
    }

    private static String blank(String value) {
        return value == null ? "" : value.trim();
    }

    public record RefreshResponse(int inserted, int updated, int duplicates) {
    }

    public record ProviderRefreshResponse(String provider, String status, int inserted, int updated,
                                          int duplicates, String errorMessage) {
    }

    public record JobResponse(UUID id, String sourceCode, String externalId, String title,
                              String company, String description, String location,
                              EmploymentType employmentType, ExperienceLevel experienceLevel,
                              Double minYears, Double maxYears, Integer salaryMin,
                              Integer salaryMax, String salaryCurrency, RemoteStatus remoteStatus,
                              java.time.Instant postedAt, java.time.Instant expiresAt,
                              String applicationUrl, List<String> requiredSkills,
                              List<String> preferredSkills) {
    }
}

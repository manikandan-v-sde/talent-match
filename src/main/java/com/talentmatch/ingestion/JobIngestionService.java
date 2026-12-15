package com.talentmatch.ingestion;

import com.talentmatch.candidate.Skill;
import com.talentmatch.candidate.SkillCategory;
import com.talentmatch.candidate.SkillRepository;
import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.common.retry.RetryExecutor;
import com.talentmatch.configuration.TalentMatchProperties;
import com.talentmatch.job.Company;
import com.talentmatch.job.CompanyRepository;
import com.talentmatch.job.Job;
import com.talentmatch.job.JobRepository;
import com.talentmatch.job.JobSkill;
import com.talentmatch.job.JobStatus;
import com.talentmatch.jobsource.JobSourceProvider;
import com.talentmatch.jobsource.JobSourceRepository;
import com.talentmatch.jobsource.RawJob;
import com.talentmatch.resume.CanonicalSkill;
import com.talentmatch.resume.SkillDictionary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class JobIngestionService {

    private static final Logger log = LoggerFactory.getLogger(JobIngestionService.class);
    private final JobRepository jobs;
    private final CompanyRepository companies;
    private final SkillRepository skills;
    private final JobSourceRepository sources;
    private final JobIngestionRunRepository runs;
    private final CatalogStateRepository catalog;
    private final TalentMatchProperties properties;
    private final MeterRegistry meterRegistry;
    private final CacheManager cacheManager;
    private final TransactionTemplate transactions;

    public JobIngestionService(JobRepository jobs, CompanyRepository companies, SkillRepository skills,
                               JobSourceRepository sources, JobIngestionRunRepository runs, CatalogStateRepository catalog,
                               TalentMatchProperties properties, MeterRegistry meterRegistry, CacheManager cacheManager,
                               PlatformTransactionManager transactionManager) {
        this.jobs = jobs;
        this.companies = companies;
        this.skills = skills;
        this.sources = sources;
        this.runs = runs;
        this.catalog = catalog;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.cacheManager = cacheManager;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public List<JobIngestionRun> ingestEnabled(List<JobSourceProvider> providers) {
        return providers.stream().filter(JobSourceProvider::enabled).map(this::ingest).toList();
    }

    public JobIngestionRun ingest(JobSourceProvider provider) {
        syncEnabled(provider);
        JobIngestionRun run = runs.save(JobIngestionRun.start(provider.code()));
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            List<RawJob> fetched = RetryExecutor.execute(
                    properties.ingestion().retryAttempts(),
                    properties.ingestion().retryInitialDelay(),
                    provider::fetch
            );
            int inserted = 0;
            int updated = 0;
            int duplicates = 0;
            Set<String> seen = new HashSet<>();
            for (RawJob raw : fetched) {
                if (raw.externalId() == null || raw.externalId().isBlank() || raw.title() == null || raw.title().isBlank()) {
                    duplicates++;
                    continue;
                }
                UpsertResult result = transactions.execute(status -> upsert(provider.code(), raw));
                if (result == UpsertResult.INSERTED) {
                    inserted++;
                } else if (result == UpsertResult.UPDATED) {
                    updated++;
                } else {
                    duplicates++;
                }
                seen.add(raw.externalId());
            }
            if (provider.fullSnapshot()) {
                transactions.executeWithoutResult(status -> expireMissing(provider.code(), seen));
            }
            int fetchedCount = fetched.size();
            int insertedCount = inserted;
            int updatedCount = updated;
            int duplicateCount = duplicates;
            transactions.executeWithoutResult(status -> finishSuccess(run, provider.code(), fetchedCount, insertedCount, updatedCount, duplicateCount));
            evictJobCache();
            log.info("Ingestion {} fetched={} inserted={} updated={} duplicates={}", provider.code(), fetchedCount, insertedCount, updatedCount, duplicateCount);
            return run;
        } catch (RuntimeException ex) {
            log.warn("Ingestion {} failed: {}", provider.code(), ex.getMessage());
            transactions.executeWithoutResult(status -> finishFailure(run, provider.code(), ex.getMessage()));
            return run;
        } finally {
            sample.stop(meterRegistry.timer("talentmatch.ingestion"));
        }
    }

    private void syncEnabled(JobSourceProvider provider) {
        transactions.executeWithoutResult(status -> sources.findById(provider.code()).ifPresent(source -> {
            source.setEnabled(provider.enabled());
            if (!provider.enabled()) {
                source.setLastStatus("DISABLED");
            }
            source.touch();
        }));
    }

    private UpsertResult upsert(String sourceCode, RawJob raw) {
        String url = TextNormalizer.urlKey(raw.applicationUrl());
        String hash = JobFingerprint.hash(raw.company(), raw.title(), raw.location());
        boolean complete = JobFingerprint.complete(raw.company(), raw.title(), raw.location());
        Optional<Job> existing = jobs.findBySourceCodeAndExternalId(sourceCode, raw.externalId());
        if (existing.isEmpty() && !url.isBlank()) {
            Optional<Job> byUrl = jobs.findByNormalizedUrl(url);
            if (byUrl.isPresent()) {
                byUrl.get().setLastSeenAt(Instant.now());
                return UpsertResult.DUPLICATE;
            }
        }
        if (existing.isEmpty() && complete) {
            Optional<Job> byHash = jobs.findByContentHash(hash);
            if (byHash.isPresent()) {
                byHash.get().setLastSeenAt(Instant.now());
                return UpsertResult.DUPLICATE;
            }
        }
        Job job = existing.orElseGet(Job::create);
        boolean isNew = job.getId() == null;
        boolean changed = isNew || changed(job, raw, hash);
        apply(job, sourceCode, raw, url, hash);
        if (isNew) {
            jobs.save(job);
            return UpsertResult.INSERTED;
        }
        return changed ? UpsertResult.UPDATED : UpsertResult.DUPLICATE;
    }

    private void apply(Job job, String sourceCode, RawJob raw, String url, String hash) {
        Instant now = Instant.now();
        if (job.getFirstSeenAt() == null) {
            job.setFirstSeenAt(now);
        }
        job.setLastSeenAt(now);
        job.setSourceCode(sourceCode);
        job.setExternalId(TextNormalizer.clip(raw.externalId(), 200));
        job.setTitle(TextNormalizer.clip(raw.title(), 300));
        job.setNormalizedTitle(TextNormalizer.clip(TextNormalizer.titleKey(raw.title()), 300));
        job.setDescription(TextNormalizer.clip(raw.description(), 20000));
        job.setLocation(TextNormalizer.clip(raw.location(), 300));
        job.setNormalizedLocation(TextNormalizer.clip(TextNormalizer.locationKey(raw.location()), 300));
        job.setEmploymentType(raw.employmentType());
        job.setExperienceLevel(raw.experienceLevel());
        job.setMinYears(raw.minYears());
        job.setMaxYears(raw.maxYears());
        job.setSalaryMin(raw.salaryMin());
        job.setSalaryMax(raw.salaryMax());
        job.setSalaryCurrency(raw.currency() == null ? null : TextNormalizer.clip(raw.currency(), 3));
        job.setRemoteStatus(raw.remoteStatus());
        job.setPostedAt(raw.postedAt());
        job.setExpiresAt(raw.expiresAt());
        job.setApplicationUrl(TextNormalizer.clip(raw.applicationUrl(), 1000));
        job.setNormalizedUrl(url.isBlank() ? null : TextNormalizer.clip(url, 1000));
        job.setContentHash(hash);
        job.setCompany(company(raw.company()));
        boolean expired = raw.expiresAt() != null && raw.expiresAt().isBefore(now);
        job.setStatus(expired ? JobStatus.EXPIRED : JobStatus.ACTIVE);
        replaceSkills(job, raw);
    }

    private boolean changed(Job job, RawJob raw, String hash) {
        return !hash.equals(job.getContentHash())
                || !java.util.Objects.equals(job.getDescription(), TextNormalizer.clip(raw.description(), 20000))
                || !java.util.Objects.equals(job.getSalaryMin(), raw.salaryMin())
                || !java.util.Objects.equals(job.getSalaryMax(), raw.salaryMax());
    }

    private void replaceSkills(Job job, RawJob raw) {
        job.getSkills().clear();
        if (job.getId() != null) {
            jobs.flush();
        }
        Set<String> seen = new HashSet<>();
        if (raw.requiredSkills() != null) {
            for (String name : raw.requiredSkills()) {
                addSkill(job, name, true, seen);
            }
        }
        if (raw.preferredSkills() != null) {
            for (String name : raw.preferredSkills()) {
                addSkill(job, name, false, seen);
            }
        }
    }

    private void addSkill(Job job, String name, boolean required, Set<String> seen) {
        Skill skill = resolveSkill(name);
        if (skill == null || !seen.add(skill.getNormalizedName())) {
            return;
        }
        job.getSkills().add(JobSkill.of(job, skill, required));
    }

    private Skill resolveSkill(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        Optional<CanonicalSkill> known = SkillDictionary.normalize(raw);
        String key = known.map(CanonicalSkill::normalizedName).orElseGet(() -> TextNormalizer.skillKey(raw));
        if (key.isBlank()) {
            return null;
        }
        String display = known.map(CanonicalSkill::displayName).orElseGet(() -> TextNormalizer.clip(raw.trim(), 120));
        SkillCategory category = known.map(CanonicalSkill::category).orElse(SkillCategory.OTHER);
        return skills.findByNormalizedName(key).orElseGet(() -> skills.save(new Skill(key, display, category)));
    }

    private Company company(String name) {
        String key = TextNormalizer.companyKey(name);
        if (key.isBlank()) {
            return null;
        }
        String clipped = TextNormalizer.clip(key, 200);
        return companies.findByNormalizedName(clipped)
                .orElseGet(() -> companies.save(new Company(TextNormalizer.clip(name, 200), clipped)));
    }

    private void expireMissing(String sourceCode, Set<String> seen) {
        for (Job job : jobs.findBySourceCodeAndStatus(sourceCode, JobStatus.ACTIVE)) {
            if (!seen.contains(job.getExternalId())) {
                job.setStatus(JobStatus.EXPIRED);
            }
        }
    }

    private void finishSuccess(JobIngestionRun run, String sourceCode, int fetched, int inserted, int updated, int duplicates) {
        run.succeed(fetched, inserted, updated, duplicates);
        runs.save(run);
        sources.findById(sourceCode).ifPresent(source -> {
            source.setEnabled(true);
            source.setLastStatus("SUCCEEDED");
            source.setLastError(null);
            source.setLastSuccessAt(Instant.now());
            source.touch();
        });
        catalog.findById((short) 1).ifPresent(CatalogState::bump);
    }

    private void finishFailure(JobIngestionRun run, String sourceCode, String message) {
        run.fail(message);
        runs.save(run);
        sources.findById(sourceCode).ifPresent(source -> {
            source.setLastStatus("FAILED");
            source.setLastError(TextNormalizer.clip(message, 500));
            source.touch();
        });
    }

    private void evictJobCache() {
        Cache cache = cacheManager.getCache(com.talentmatch.configuration.CacheConfig.JOBS);
        if (cache != null) {
            cache.clear();
        }
    }

    private enum UpsertResult {
        INSERTED,
        UPDATED,
        DUPLICATE
    }
}

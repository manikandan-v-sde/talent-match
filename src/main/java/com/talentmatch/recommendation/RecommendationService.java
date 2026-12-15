package com.talentmatch.recommendation;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateService;
import com.talentmatch.candidate.CandidateSkill;
import com.talentmatch.common.api.PageResponse;
import com.talentmatch.common.exception.ApiException;
import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.common.text.TitleDictionary;
import com.talentmatch.configuration.TalentMatchProperties;
import com.talentmatch.feedback.FeedbackType;
import com.talentmatch.feedback.RecommendationFeedback;
import com.talentmatch.feedback.RecommendationFeedbackRepository;
import com.talentmatch.ingestion.CatalogStateRepository;
import com.talentmatch.job.Job;
import com.talentmatch.job.JobRepository;
import com.talentmatch.job.JobResponse;
import com.talentmatch.job.JobSkill;
import com.talentmatch.preferences.JobPreference;
import com.talentmatch.preferences.JobPreferenceRepository;
import com.talentmatch.preferences.PreferenceService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);
    private final CandidateService candidates;
    private final JobPreferenceRepository preferences;
    private final JobRepository jobs;
    private final RecommendationRepository recommendations;
    private final RecommendationFeedbackRepository feedback;
    private final CatalogStateRepository catalog;
    private final RecommendationEngine engine;
    private final TalentMatchProperties properties;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redis;
    private final MeterRegistry meterRegistry;
    private final TransactionTemplate transactions;

    public RecommendationService(CandidateService candidates, JobPreferenceRepository preferences, JobRepository jobs,
                                 RecommendationRepository recommendations, RecommendationFeedbackRepository feedback,
                                 CatalogStateRepository catalog, TalentMatchProperties properties, ObjectMapper objectMapper,
                                 StringRedisTemplate redis, MeterRegistry meterRegistry, PlatformTransactionManager transactionManager) {
        this.candidates = candidates;
        this.preferences = preferences;
        this.jobs = jobs;
        this.recommendations = recommendations;
        this.feedback = feedback;
        this.catalog = catalog;
        this.engine = new RecommendationEngine();
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.redis = redis;
        this.meterRegistry = meterRegistry;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public List<RecommendationResponse> generate() {
        return load(true);
    }

    public PageResponse<RecommendationResponse> list(int page, int size) {
        List<RecommendationResponse> all = load(false);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        int from = safePage * safeSize;
        if (from >= all.size()) {
            return new PageResponse<>(List.of(), safePage, safeSize, all.size(), pages(all.size(), safeSize));
        }
        int to = Math.min(from + safeSize, all.size());
        return new PageResponse<>(all.subList(from, to), safePage, safeSize, all.size(), pages(all.size(), safeSize));
    }

    public RecommendationResponse get(UUID id) {
        return transactions.execute(status -> {
            CandidateProfile profile = candidates.requireProfile();
            Recommendation recommendation = recommendations.findByIdAndCandidateId(id, profile.getId())
                    .orElseThrow(() -> ApiException.notFound("Recommendation was not found"));
            return toResponse(recommendation);
        });
    }

    private List<RecommendationResponse> load(boolean force) {
        Context context = transactions.execute(status -> context());
        if (!force) {
            List<RecommendationResponse> cached = readCache(context.key());
            if (cached != null) {
                return cached;
            }
            List<RecommendationResponse> stored = transactions.execute(status -> readFresh(context));
            if (stored != null) {
                writeCache(context.key(), stored);
                return stored;
            }
        }
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            List<RecommendationResponse> generated = transactions.execute(status -> generate(context));
            writeCache(context.key(), generated);
            return generated;
        } finally {
            sample.stop(meterRegistry.timer("talentmatch.recommendation.calculate"));
        }
    }

    private Context context() {
        CandidateProfile profile = candidates.requireProfile();
        JobPreference preference = preferences.findDetailedByCandidateId(profile.getId())
                .orElseThrow(() -> ApiException.notFound("Job preferences were not found"));
        long catalogVersion = catalog.findById((short) 1).orElseThrow().getVersion();
        long feedbackCount = feedback.countByCandidateId(profile.getId());
        TalentMatchProperties.Weights weights = properties.recommendation().weights();
        String key = "talentmatch:rec:" + profile.getId()
                + ":" + profile.getProfileVersion()
                + ":" + preference.getPreferenceVersion()
                + ":" + catalogVersion
                + ":" + feedbackCount
                + ":" + weights.requiredSkills() + ":" + weights.preferredSkills() + ":" + weights.title()
                + ":" + weights.experience() + ":" + weights.location() + ":" + weights.preferences();
        return new Context(profile.getId(), profile.getProfileVersion(), preference.getPreferenceVersion(), catalogVersion, feedbackCount, key);
    }

    private List<RecommendationResponse> readFresh(Context context) {
        List<Recommendation> rows = recommendations.findAllForCandidate(context.candidateId());
        boolean fresh = !rows.isEmpty() && rows.stream().allMatch(row ->
                row.getProfileVersion() == context.profileVersion()
                        && row.getPreferenceVersion() == context.preferenceVersion()
                        && row.getCatalogVersion() == context.catalogVersion());
        if (!fresh) {
            return null;
        }
        return rows.stream()
                .sorted(Comparator.comparingDouble(Recommendation::getScore).reversed()
                        .thenComparing(Comparator.comparingDouble(Recommendation::getRequiredCoverage).reversed()))
                .map(this::toResponse)
                .toList();
    }

    private List<RecommendationResponse> generate(Context context) {
        CandidateProfile profile = candidates.requireProfile();
        JobPreference preference = preferences.findDetailedByCandidateId(profile.getId()).orElseThrow();
        List<RecommendationFeedback> feedbackRows = feedback.findByCandidateId(profile.getId());
        Set<UUID> dismissed = new HashSet<>();
        Map<String, Integer> relevant = new HashMap<>();
        Map<String, Integer> notRelevant = new HashMap<>();
        for (RecommendationFeedback row : feedbackRows) {
            if (row.getFeedbackType() == FeedbackType.DISMISS) {
                dismissed.add(row.getJob().getId());
            }
            String title = TitleDictionary.canonical(row.getJob().getTitle());
            if (row.getFeedbackType() == FeedbackType.RELEVANT) {
                relevant.merge(title, 1, Integer::sum);
            } else if (row.getFeedbackType() == FeedbackType.NOT_RELEVANT) {
                notRelevant.merge(title, 1, Integer::sum);
            }
        }
        List<Job> active = jobs.findActiveWithDetails(Instant.now()).stream()
                .filter(job -> !dismissed.contains(job.getId()))
                .toList();
        MatchInput.CandidateView candidate = candidateView(profile, preference, relevant, notRelevant);
        ScoringWeights weights = weights();
        List<ScoredMatch> ranked = engine.rank(candidate, active.stream().map(this::jobView).toList(), weights, properties.recommendation().resultLimit());
        Map<String, Job> byId = new HashMap<>();
        for (Job job : active) {
            byId.put(job.getId().toString(), job);
        }
        recommendations.deleteByCandidateId(profile.getId());
        List<RecommendationResponse> responses = new ArrayList<>();
        for (ScoredMatch match : ranked) {
            Job job = byId.get(match.jobId());
            if (job == null) {
                continue;
            }
            Recommendation saved = recommendations.save(Recommendation.create(
                    profile,
                    job,
                    match.breakdown().overall(),
                    match.breakdown().requiredSkillScore(),
                    write(match.breakdown()),
                    match.explanation(),
                    context.profileVersion(),
                    context.preferenceVersion(),
                    context.catalogVersion()
            ));
            responses.add(new RecommendationResponse(saved.getId(), saved.getScore(), match.breakdown(), match.explanation(), JobResponse.summary(job)));
        }
        return List.copyOf(responses);
    }

    private MatchInput.CandidateView candidateView(CandidateProfile profile, JobPreference preference,
                                                   Map<String, Integer> relevant, Map<String, Integer> notRelevant) {
        Set<String> skillKeys = new HashSet<>();
        Map<String, String> labels = new HashMap<>();
        for (CandidateSkill skill : profile.getSkills()) {
            skillKeys.add(skill.getSkill().getNormalizedName());
            labels.put(skill.getSkill().getNormalizedName(), skill.getSkill().getDisplayName());
        }
        List<String> history = profile.getExperiences().stream().map(experience -> experience.getTitle()).toList();
        Set<String> preferredSkills = new HashSet<>();
        for (var skill : preference.getPreferredSkills()) {
            preferredSkills.add(skill.getNormalizedName());
            labels.putIfAbsent(skill.getNormalizedName(), skill.getSkillName());
        }
        List<MatchInput.LocationView> locations = preference.getLocations().stream()
                .map(location -> new MatchInput.LocationView(location.getCity(), location.getRegion(), location.getCountry(), location.isRemoteOk()))
                .toList();
        return new MatchInput.CandidateView(
                skillKeys,
                labels,
                profile.getYearsOfExperience(),
                profile.getCurrentTitle(),
                history,
                preference.getExperienceLevel(),
                preference.getTitles().stream().map(title -> title.getTitle()).toList(),
                preferredSkills,
                locations,
                PreferenceService.employmentTypes(preference),
                PreferenceService.workModes(preference),
                preference.getSalaryMin(),
                preference.getSalaryMax(),
                preference.getExcludedCompanies().stream().map(company -> company.getNormalizedName()).collect(java.util.stream.Collectors.toSet()),
                relevant,
                notRelevant
        );
    }

    private MatchInput.JobView jobView(Job job) {
        Set<String> required = new HashSet<>();
        Set<String> preferred = new HashSet<>();
        Map<String, String> labels = new HashMap<>();
        for (JobSkill skill : job.getSkills()) {
            String key = skill.getSkill().getNormalizedName();
            labels.put(key, skill.getSkill().getDisplayName());
            if (skill.isRequired()) {
                required.add(key);
            } else {
                preferred.add(key);
            }
        }
        return new MatchInput.JobView(
                job.getId().toString(),
                job.getTitle(),
                job.getCompany() == null ? "" : TextNormalizer.companyKey(job.getCompany().getName()),
                job.getCompany() == null ? null : job.getCompany().getName(),
                job.getLocation(),
                job.getRemoteStatus(),
                job.getEmploymentType(),
                job.getExperienceLevel(),
                job.getMinYears(),
                job.getMaxYears(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                required,
                preferred,
                labels,
                job.isExpired(Instant.now()),
                job.getPostedAt()
        );
    }

    private ScoringWeights weights() {
        TalentMatchProperties.Weights weights = properties.recommendation().weights();
        return new ScoringWeights(weights.requiredSkills(), weights.preferredSkills(), weights.title(),
                weights.experience(), weights.location(), weights.preferences());
    }

    private RecommendationResponse toResponse(Recommendation recommendation) {
        ScoreBreakdown breakdown;
        try {
            breakdown = objectMapper.readValue(recommendation.getBreakdownJson(), ScoreBreakdown.class);
        } catch (Exception ex) {
            throw ApiException.badRequest("Stored recommendation explanation could not be read");
        }
        return new RecommendationResponse(recommendation.getId(), recommendation.getScore(), breakdown, recommendation.getExplanation(), JobResponse.summary(recommendation.getJob()));
    }

    private String write(ScoreBreakdown breakdown) {
        try {
            return objectMapper.writeValueAsString(breakdown);
        } catch (Exception ex) {
            throw new IllegalStateException("Recommendation breakdown could not be stored", ex);
        }
    }

    private List<RecommendationResponse> readCache(String key) {
        try {
            String json = redis.opsForValue().get(key);
            if (json == null) {
                return null;
            }
            JavaType type = objectMapper.getTypeFactory().constructCollectionType(List.class, RecommendationResponse.class);
            return objectMapper.readValue(json, type);
        } catch (Exception ex) {
            log.warn("Recommendation cache read failed");
            return null;
        }
    }

    private void writeCache(String key, List<RecommendationResponse> responses) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(responses), properties.recommendation().cacheTtl());
        } catch (Exception ex) {
            log.warn("Recommendation cache write failed");
        }
    }

    private static int pages(int total, int size) {
        return size == 0 ? 0 : (total + size - 1) / size;
    }

    private record Context(UUID candidateId, long profileVersion, long preferenceVersion, long catalogVersion, long feedbackCount, String key) {
    }

    public record RecommendationResponse(UUID id, double score, ScoreBreakdown breakdown, String explanation, JobResponse job) {
    }
}

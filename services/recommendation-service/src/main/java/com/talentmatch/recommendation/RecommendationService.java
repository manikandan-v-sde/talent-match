package com.talentmatch.recommendation;

import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.common.text.TitleDictionary;
import com.talentmatch.candidate.CandidateData;
import com.talentmatch.candidate.CandidatePreferences;
import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.preferences.WorkMode;
import com.talentmatch.resume.CanonicalSkill;
import com.talentmatch.resume.ParsedResume;
import com.talentmatch.recommendation.MatchInput.CandidateView;
import com.talentmatch.recommendation.MatchInput.JobView;
import com.talentmatch.recommendation.MatchInput.LocationView;
import com.talentmatch.recommendation.ScoreBreakdown;
import com.talentmatch.recommendation.ScoredMatch;
import com.talentmatch.recommendation.ScoringWeights;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class RecommendationService {

    private static final ScoringWeights DEFAULT_WEIGHTS =
            new ScoringWeights(0.25, 0.15, 0.20, 0.15, 0.15, 0.10);

    private final JobCatalogClient jobCatalog;
    private final CandidateDataClient candidateData;
    private final FeedbackRepository feedback;
    private final RecommendationPersistence persistence;
    private final RecommendationEngine engine = new RecommendationEngine();

    public RecommendationService(JobCatalogClient jobCatalog, CandidateDataClient candidateData,
                                 FeedbackRepository feedback, RecommendationPersistence persistence) {
        this.jobCatalog = jobCatalog;
        this.candidateData = candidateData;
        this.feedback = feedback;
        this.persistence = persistence;
    }

    public List<RecommendationResponse> recommend(java.util.UUID userId, RecommendationRequest request) {
        CandidateDataClient.CandidateSnapshot snapshot = candidateData.load(userId);
        List<FeedbackRecord> feedbackRows = feedback.findAllByUserId(userId);
        Set<UUID> dismissedJobIds = new HashSet<>();
        Map<String, Integer> relevantTitles = new HashMap<>();
        Map<String, Integer> notRelevantTitles = new HashMap<>();
        for (FeedbackRecord row : feedbackRows) {
            if (row.getType() == FeedbackType.DISMISS) {
                dismissedJobIds.add(row.getJobId());
            } else if (row.getType() == FeedbackType.RELEVANT) {
                relevantTitles.merge(TitleDictionary.canonical(row.getJobTitle()), 1, Integer::sum);
            } else if (row.getType() == FeedbackType.NOT_RELEVANT) {
                notRelevantTitles.merge(TitleDictionary.canonical(row.getJobTitle()), 1, Integer::sum);
            }
        }
        CandidateView candidate = candidateView(snapshot.candidate(), snapshot.parsedResume(),
                relevantTitles, notRelevantTitles);
        List<JobCatalogClient.JobItem> catalogJobs = jobCatalog.activeJobs().stream()
                .filter(job -> !dismissedJobIds.contains(job.id()))
                .toList();
        List<JobView> jobViews = catalogJobs.stream().map(RecommendationService::jobView).toList();
        Map<String, JobCatalogClient.JobItem> byId = new HashMap<>();
        for (JobCatalogClient.JobItem job : catalogJobs) {
            byId.put(job.id().toString(), job);
        }

        int limit = request.limit() == null ? 50 : Math.min(Math.max(request.limit(), 1), 50);
        List<ScoredMatch> ranked = engine.rank(candidate, jobViews, DEFAULT_WEIGHTS, limit);
        List<RecommendationResponse> results = new ArrayList<>(ranked.size());
        for (ScoredMatch match : ranked) {
            JobCatalogClient.JobItem job = byId.get(match.jobId());
            if (job != null) {
                results.add(new RecommendationResponse(
                        UUID.randomUUID(), job.id(), match.breakdown().overall(), match.breakdown(), match.explanation(),
                        job.title(), job.company(), job.location(), job.applicationUrl()
                ));
            }
        }
        return persistence.replace(userId, results);
    }

    public List<RecommendationResponse> list(UUID userId) {
        return persistence.list(userId);
    }

    public RecommendationResponse get(UUID userId, UUID id) {
        return persistence.get(userId, id);
    }

    private static CandidateView candidateView(CandidateData candidateData, ParsedResume parsedResume,
                                               Map<String, Integer> relevantTitles,
                                               Map<String, Integer> notRelevantTitles) {
        CandidateProfile profile = candidateData.profile();
        CandidatePreferences preferences = candidateData.preferences();
        boolean useConfirmedProfile = candidateData.profileConfirmed();
        List<String> skills = useConfirmedProfile ? profile.skills() : parsedSkills(parsedResume);
        Double yearsOfExperience = !useConfirmedProfile && parsedResume != null
                ? parsedResume.yearsOfExperience() : profile.yearsOfExperience();
        String currentTitle = !useConfirmedProfile && parsedResume != null
                ? parsedResume.currentTitle() : profile.currentTitle();
        List<String> historyTitles = !useConfirmedProfile && parsedResume != null
                ? parsedResume.previousTitles() : profile.historyTitles();
        Map<String, String> skillLabels = labels(skills);
        Set<String> candidateSkills = normalize(skills);
        Set<String> preferredSkills = normalize(preferences.preferredSkills());
        skillLabels.putAll(labels(preferences.preferredSkills()));
        List<LocationView> locations = preferences.locations().stream()
                .map(location -> new LocationView(location.city(), location.region(), location.country(), location.remoteOk()))
                .toList();
        Set<String> excludedCompanies = new HashSet<>();
        preferences.excludedCompanies().stream()
                .map(TextNormalizer::companyKey)
                .filter(value -> !value.isBlank())
                .forEach(excludedCompanies::add);
        return new CandidateView(
                candidateSkills,
                skillLabels,
                yearsOfExperience,
                currentTitle,
                historyTitles,
                preferences.experienceLevel(),
                preferences.preferredTitles(),
                preferredSkills,
                locations,
                preferences.employmentTypes(),
                preferences.workModes(),
                preferences.salaryMin(),
                preferences.salaryMax(),
                excludedCompanies,
                relevantTitles,
                notRelevantTitles
        );
    }

    private static List<String> parsedSkills(ParsedResume parsedResume) {
        if (parsedResume == null || parsedResume.skills() == null) {
            return List.of();
        }
        return parsedResume.skills().stream()
                .map(CanonicalSkill::displayName)
                .filter(value -> value != null && !value.isBlank())
                .toList();
    }

    private static JobView jobView(JobCatalogClient.JobItem job) {
        Set<String> required = normalize(job.requiredSkills());
        Set<String> preferred = normalize(job.preferredSkills());
        Map<String, String> labels = RecommendationService.labels(job.requiredSkills());
        RecommendationService.labels(job.preferredSkills()).forEach(labels::putIfAbsent);
        return new JobView(
                job.id().toString(),
                job.title(),
                TextNormalizer.companyKey(job.company()),
                job.company(),
                job.location(),
                job.remoteStatus() == null ? RemoteStatus.UNKNOWN : job.remoteStatus(),
                job.employmentType(),
                job.experienceLevel(),
                job.minYears(),
                job.maxYears(),
                job.salaryMin(),
                job.salaryMax(),
                required,
                preferred,
                labels,
                job.expiresAt() != null && job.expiresAt().isBefore(Instant.now()),
                job.postedAt()
        );
    }

    private static Set<String> normalize(List<String> values) {
        Set<String> normalized = new HashSet<>();
        values.stream()
                .map(TextNormalizer::skillKey)
                .filter(value -> !value.isBlank())
                .forEach(normalized::add);
        return normalized;
    }

    private static Map<String, String> labels(List<String> values) {
        Map<String, String> result = new HashMap<>();
        for (String value : values) {
            String key = TextNormalizer.skillKey(value);
            if (!key.isBlank()) {
                result.put(key, value.trim());
            }
        }
        return result;
    }

    public record RecommendationRequest(@jakarta.validation.constraints.Min(1)
                                        @jakarta.validation.constraints.Max(50) Integer limit) {
    }

    public record RecommendationResponse(
            java.util.UUID id,
            java.util.UUID jobId,
            double score,
            ScoreBreakdown breakdown,
            String explanation,
            String title,
            String company,
            String location,
            String applicationUrl
    ) {
    }
}

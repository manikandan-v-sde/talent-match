package com.talentmatch.recommendation;

import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.common.text.TitleDictionary;
import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import com.talentmatch.preferences.WorkMode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Deterministic weighted ranker.
 * <p>
 * Time is O(J * (S + T)): J jobs, S skills on a job, T titles compared for that job.
 * Skill membership tests are hash lookups. Space is O(J + S) for the ranked list and the candidate skill set.
 * This is not a machine-learning model.
 * <p>
 * Required-skill coverage and preferred-skill coverage are separate components so the same skill is not scored twice.
 * A missing required-skill list contributes only to the required component. Job skills marked preferred contribute only
 * to the preferred component. When a side has no data, that component is neutral (0.5) and the explanation says so.
 */
public class RecommendationEngine {

    public List<ScoredMatch> rank(MatchInput.CandidateView candidate, List<MatchInput.JobView> jobs, ScoringWeights weights, int limit) {
        List<ScoredMatch> scored = new ArrayList<>();
        for (MatchInput.JobView job : jobs) {
            if (job.expired()) {
                continue;
            }
            if (job.companyKey() != null && candidate.excludedCompanies().contains(job.companyKey())) {
                continue;
            }
            scored.add(score(candidate, job, weights));
        }
        scored.sort(Comparator
                .comparingDouble((ScoredMatch match) -> match.breakdown().overall()).reversed()
                .thenComparing(Comparator.comparingDouble((ScoredMatch match) -> match.breakdown().requiredSkillScore()).reversed())
                .thenComparing(match -> postedSortKey(jobs, match.jobId()), Comparator.reverseOrder())
                .thenComparing(ScoredMatch::jobId));
        if (limit > 0 && scored.size() > limit) {
            return List.copyOf(scored.subList(0, limit));
        }
        return List.copyOf(scored);
    }

    public ScoredMatch score(MatchInput.CandidateView candidate, MatchInput.JobView job, ScoringWeights weights) {
        List<String> notes = new ArrayList<>();
        Set<String> candidateSkills = candidate.skills() == null ? Set.of() : candidate.skills();
        if (candidateSkills.isEmpty()) {
            notes.add("Candidate profile has no skills, so skill coverage is incomplete.");
        }

        SkillScore required = coverage(job.requiredSkills(), candidateSkills, job.skillLabels(), true);
        SkillScore preferred = preferredScore(candidate, job, notes);
        if (job.requiredSkills() == null || job.requiredSkills().isEmpty()) {
            notes.add("Job lists no required skills; that component is neutral.");
            required = new SkillScore(0.5, List.of(), List.of());
        }
        double title = titleScore(candidate, job, notes);
        double experience = experienceScore(candidate, job, notes);
        double location = locationScore(candidate, job, notes);
        double preferences = preferenceScore(candidate, job, notes);
        double feedback = feedbackAdjustment(candidate, job, notes);

        double requiredPoints = round1(required.score * weights.requiredSkills() * 100);
        double preferredPoints = round1(preferred.score * weights.preferredSkills() * 100);
        double titlePoints = round1(title * weights.title() * 100);
        double experiencePoints = round1(experience * weights.experience() * 100);
        double locationPoints = round1(location * weights.location() * 100);
        double preferencePoints = round1(preferences * weights.preferences() * 100);
        double overall = clamp(round1(requiredPoints + preferredPoints + titlePoints + experiencePoints + locationPoints + preferencePoints + feedback));

        List<String> matched = labels(intersection(candidateSkills, union(job.requiredSkills(), job.preferredSkills())), job.skillLabels(), candidate.skillLabels());
        ScoreBreakdown breakdown = new ScoreBreakdown(
                round2(required.score),
                round2(preferred.score),
                round2(title),
                round2(experience),
                round2(location),
                round2(preferences),
                requiredPoints,
                preferredPoints,
                titlePoints,
                experiencePoints,
                locationPoints,
                preferencePoints,
                round1(feedback),
                overall,
                matched,
                required.missing,
                labels(job.preferredSkills(), job.skillLabels(), candidate.skillLabels()),
                List.copyOf(notes)
        );
        return new ScoredMatch(job.id(), breakdown, explain(job, breakdown));
    }

    private static SkillScore preferredScore(MatchInput.CandidateView candidate, MatchInput.JobView job, List<String> notes) {
        boolean jobSide = job.preferredSkills() != null && !job.preferredSkills().isEmpty();
        boolean candidateSide = candidate.preferredSkills() != null && !candidate.preferredSkills().isEmpty();
        if (!jobSide && !candidateSide) {
            notes.add("No preferred skills were listed on the job or the candidate; that component is neutral.");
            return new SkillScore(0.5, List.of(), List.of());
        }
        double total = 0;
        int parts = 0;
        List<String> missing = new ArrayList<>();
        if (jobSide) {
            SkillScore jobPreferred = coverage(job.preferredSkills(), candidate.skills(), job.skillLabels(), false);
            total += jobPreferred.score;
            parts++;
            missing.addAll(jobPreferred.missing);
        }
        if (candidateSide) {
            Set<String> jobSkills = union(job.requiredSkills(), job.preferredSkills());
            SkillScore wanted = coverage(candidate.preferredSkills(), jobSkills, candidate.skillLabels(), false);
            total += wanted.score;
            parts++;
            if (!jobSide) {
                missing.addAll(wanted.missing);
            }
        }
        return new SkillScore(total / parts, List.of(), List.copyOf(missing));
    }

    private static double titleScore(MatchInput.CandidateView candidate, MatchInput.JobView job, List<String> notes) {
        List<String> titles = new ArrayList<>();
        if (candidate.preferredTitles() != null) {
            titles.addAll(candidate.preferredTitles());
        }
        boolean usedFallback = titles.isEmpty();
        if (usedFallback) {
            if (candidate.currentTitle() != null && !candidate.currentTitle().isBlank()) {
                titles.add(candidate.currentTitle());
            }
            if (candidate.historyTitles() != null) {
                titles.addAll(candidate.historyTitles());
            }
            notes.add("No preferred job titles were saved; title relevance uses the resume titles.");
        }
        if (titles.isEmpty() || job.title() == null || job.title().isBlank()) {
            notes.add("Title data is incomplete; title relevance is neutral.");
            return 0.5;
        }
        double best = 0;
        for (String title : titles) {
            best = Math.max(best, TitleDictionary.similarity(title, job.title()));
        }
        return best;
    }

    private static double experienceScore(MatchInput.CandidateView candidate, MatchInput.JobView job, List<String> notes) {
        Double years = candidate.years();
        if (years == null) {
            notes.add("Years of experience were not extracted; experience compatibility is neutral.");
            return 0.5;
        }
        Double min = job.minYears();
        Double max = job.maxYears();
        if (min == null && max == null && job.experienceLevel() != null) {
            double[] band = band(job.experienceLevel());
            min = band[0];
            max = band[1];
        }
        if (min == null && max == null) {
            notes.add("Job does not state an experience range; experience compatibility is neutral.");
            return 0.5;
        }
        if (min != null && years < min) {
            return Math.max(0, 1 - ((min - years) / 5.0));
        }
        if (max != null && years > max) {
            return Math.max(0.4, 1 - ((years - max) / 10.0));
        }
        return 1;
    }

    private static double[] band(ExperienceLevel level) {
        return switch (level) {
            case JUNIOR -> new double[]{0, 2};
            case MID -> new double[]{2, 5};
            case SENIOR -> new double[]{5, 10};
            case LEAD -> new double[]{8, 30};
        };
    }

    private static double locationScore(MatchInput.CandidateView candidate, MatchInput.JobView job, List<String> notes) {
        Set<WorkMode> modes = candidate.workModes() == null ? Set.of() : candidate.workModes();
        List<MatchInput.LocationView> locations = candidate.locations() == null ? List.of() : candidate.locations();
        boolean wantsRemote = modes.contains(WorkMode.REMOTE) || locations.stream().anyMatch(MatchInput.LocationView::remoteOk);
        boolean wantsHybrid = modes.contains(WorkMode.HYBRID);
        boolean wantsOnsite = modes.contains(WorkMode.ONSITE);
        boolean noMode = modes.isEmpty();
        RemoteStatus remote = job.remoteStatus() == null ? RemoteStatus.UNKNOWN : job.remoteStatus();

        if (remote == RemoteStatus.REMOTE && (noMode || wantsRemote)) {
            return 1;
        }
        double modeScore = switch (remote) {
            case REMOTE -> (noMode || wantsRemote) ? 1.0 : 0.35;
            case HYBRID -> (noMode || wantsHybrid || wantsRemote) ? 0.85 : 0.4;
            case ONSITE -> (wantsRemote && !wantsOnsite && !wantsHybrid) ? 0.2 : (noMode ? 0.6 : 0.85);
            case UNKNOWN -> 0.5;
        };
        if (locations.isEmpty()) {
            notes.add("No preferred locations were saved; location compatibility uses work-mode only.");
            return modeScore;
        }
        String haystack = TextNormalizer.locationKey(job.location());
        double geo = 0;
        for (MatchInput.LocationView location : locations) {
            geo = Math.max(geo, geoScore(haystack, location));
        }
        if (remote == RemoteStatus.REMOTE && wantsRemote) {
            return 1;
        }
        return (modeScore + geo) / 2.0;
    }

    private static double geoScore(String haystack, MatchInput.LocationView location) {
        if (location.remoteOk() && (haystack.contains("remote") || haystack.isBlank())) {
            return 1;
        }
        if (contains(haystack, location.city())) {
            return 1;
        }
        if (contains(haystack, location.region())) {
            return 0.75;
        }
        if (contains(haystack, location.country())) {
            return 0.55;
        }
        return 0;
    }

    private static double preferenceScore(MatchInput.CandidateView candidate, MatchInput.JobView job, List<String> notes) {
        Set<EmploymentType> types = candidate.employmentTypes() == null ? Set.of() : candidate.employmentTypes();
        double employment;
        if (types.isEmpty() || job.employmentType() == null || job.employmentType() == EmploymentType.UNKNOWN) {
            employment = 0.7;
            notes.add("Employment type is incomplete; that part of the preference score is neutral.");
        } else if (types.contains(job.employmentType())) {
            employment = 1;
        } else {
            employment = 0;
        }
        double salary;
        if (candidate.salaryMin() == null && candidate.salaryMax() == null) {
            salary = 1;
            notes.add("No salary range was saved, so salary does not change the score.");
        } else if (job.salaryMin() == null && job.salaryMax() == null) {
            salary = 1;
            notes.add("Job does not publish a salary, so salary does not change the score.");
        } else {
            salary = salaryFit(candidate.salaryMin(), candidate.salaryMax(), job.salaryMin(), job.salaryMax());
        }
        return (employment + salary) / 2.0;
    }

    private static double salaryFit(Integer cMin, Integer cMax, Integer jMin, Integer jMax) {
        int candidateMin = cMin == null ? 0 : cMin;
        int candidateMax = cMax == null ? Integer.MAX_VALUE : cMax;
        int jobMin = jMin == null ? 0 : jMin;
        int jobMax = jMax == null ? Integer.MAX_VALUE : jMax;
        boolean overlap = candidateMin <= jobMax && jobMin <= candidateMax;
        if (overlap) {
            return 1;
        }
        if (candidateMin > jobMax) {
            double gap = candidateMin - jobMax;
            return Math.max(0, 1 - (gap / Math.max(candidateMin, 1)));
        }
        return 0.75;
    }

    private static double feedbackAdjustment(MatchInput.CandidateView candidate, MatchInput.JobView job, List<String> notes) {
        String canonical = TitleDictionary.canonical(job.title());
        int relevant = candidate.relevantTitles() == null ? 0 : candidate.relevantTitles().getOrDefault(canonical, 0);
        int notRelevant = candidate.notRelevantTitles() == null ? 0 : candidate.notRelevantTitles().getOrDefault(canonical, 0);
        double adjustment = Math.min(8, relevant * 4) - Math.min(16, notRelevant * 8);
        if (adjustment > 0) {
            notes.add("Previous relevant feedback on this title family added " + adjustment + " points.");
        } else if (adjustment < 0) {
            notes.add("Previous not-relevant feedback on this title family subtracted " + Math.abs(adjustment) + " points.");
        }
        return adjustment;
    }

    private static String explain(MatchInput.JobView job, ScoreBreakdown breakdown) {
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.ROOT, "Score %.1f for %s", breakdown.overall(), job.title()));
        if (job.companyName() != null && !job.companyName().isBlank()) {
            text.append(" at ").append(job.companyName());
        }
        text.append(String.format(Locale.ROOT,
                ". Points: required skills %.1f, preferred skills %.1f, title %.1f, experience %.1f, location %.1f, employment and salary %.1f, feedback %.1f.",
                breakdown.requiredPoints(), breakdown.preferredPoints(), breakdown.titlePoints(),
                breakdown.experiencePoints(), breakdown.locationPoints(), breakdown.preferencePoints(),
                breakdown.feedbackAdjustment()));
        if (!breakdown.matchedSkills().isEmpty()) {
            text.append(" Matched skills: ").append(String.join(", ", breakdown.matchedSkills())).append('.');
        }
        if (!breakdown.missingRequiredSkills().isEmpty()) {
            text.append(" Missing required skills: ").append(String.join(", ", breakdown.missingRequiredSkills())).append('.');
        }
        for (String note : breakdown.notes()) {
            text.append(' ').append(note);
        }
        return text.toString();
    }

    private static SkillScore coverage(Set<String> wanted, Set<String> have, java.util.Map<String, String> labels, boolean trackMissing) {
        if (wanted == null || wanted.isEmpty()) {
            return new SkillScore(0.5, List.of(), List.of());
        }
        Set<String> owned = have == null ? Set.of() : have;
        List<String> missing = new ArrayList<>();
        int hits = 0;
        for (String skill : wanted) {
            if (owned.contains(skill)) {
                hits++;
            } else if (trackMissing) {
                missing.add(label(skill, labels, null));
            }
        }
        return new SkillScore((double) hits / wanted.size(), List.of(), List.copyOf(missing));
    }

    private static List<String> labels(Set<String> keys, java.util.Map<String, String> primary, java.util.Map<String, String> secondary) {
        if (keys == null || keys.isEmpty()) {
            return List.of();
        }
        List<String> labels = new ArrayList<>();
        for (String key : keys) {
            labels.add(label(key, primary, secondary));
        }
        labels.sort(String::compareToIgnoreCase);
        return List.copyOf(labels);
    }

    private static String label(String key, java.util.Map<String, String> primary, java.util.Map<String, String> secondary) {
        if (primary != null && primary.get(key) != null) {
            return primary.get(key);
        }
        if (secondary != null && secondary.get(key) != null) {
            return secondary.get(key);
        }
        return key;
    }

    private static Set<String> intersection(Set<String> left, Set<String> right) {
        Set<String> result = new HashSet<>();
        if (left == null || right == null) {
            return result;
        }
        for (String value : left) {
            if (right.contains(value)) {
                result.add(value);
            }
        }
        return result;
    }

    private static Set<String> union(Set<String> left, Set<String> right) {
        Set<String> result = new HashSet<>();
        if (left != null) {
            result.addAll(left);
        }
        if (right != null) {
            result.addAll(right);
        }
        return result;
    }

    private static boolean contains(String haystack, String needle) {
        String key = TextNormalizer.locationKey(needle);
        return !key.isEmpty() && haystack.contains(key);
    }

    private static String postedSortKey(List<MatchInput.JobView> jobs, String id) {
        for (MatchInput.JobView job : jobs) {
            if (job.id().equals(id) && job.postedAt() != null) {
                return job.postedAt().toString();
            }
        }
        return "";
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(100, value));
    }

    private static double round1(double value) {
        return Math.round(value * 10.0d) / 10.0d;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0d) / 100.0d;
    }

    private record SkillScore(double score, List<String> matched, List<String> missing) {
    }
}

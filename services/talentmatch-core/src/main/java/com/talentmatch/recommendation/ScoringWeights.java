package com.talentmatch.recommendation;

public record ScoringWeights(
        double requiredSkills,
        double preferredSkills,
        double title,
        double experience,
        double location,
        double preferences
) {
    public ScoringWeights {
        double sum = requiredSkills + preferredSkills + title + experience + location + preferences;
        if (Math.abs(sum - 1.0d) > 0.001d) {
            throw new IllegalArgumentException("Scoring weights must sum to 1.0 but sum to " + sum);
        }
        if (requiredSkills < 0 || preferredSkills < 0 || title < 0 || experience < 0 || location < 0 || preferences < 0) {
            throw new IllegalArgumentException("Scoring weights cannot be negative");
        }
    }
}

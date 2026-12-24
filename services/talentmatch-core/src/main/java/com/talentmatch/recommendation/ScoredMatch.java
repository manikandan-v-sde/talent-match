package com.talentmatch.recommendation;

public record ScoredMatch(String jobId, ScoreBreakdown breakdown, String explanation) {
}

package com.talentmatch.recommendation;

import java.util.List;

public record ScoreBreakdown(
        double requiredSkillScore,
        double preferredSkillScore,
        double titleScore,
        double experienceScore,
        double locationScore,
        double preferenceScore,
        double requiredPoints,
        double preferredPoints,
        double titlePoints,
        double experiencePoints,
        double locationPoints,
        double preferencePoints,
        double feedbackAdjustment,
        double overall,
        List<String> matchedSkills,
        List<String> missingRequiredSkills,
        List<String> jobPreferredSkills,
        List<String> notes
) {
}

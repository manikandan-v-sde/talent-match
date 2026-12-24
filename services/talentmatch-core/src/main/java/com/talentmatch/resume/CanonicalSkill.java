package com.talentmatch.resume;

import com.talentmatch.candidate.SkillCategory;

public record CanonicalSkill(String normalizedName, String displayName, SkillCategory category) {
}

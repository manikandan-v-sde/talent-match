package com.talentmatch.resume;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillDictionaryTest {

    @Test
    void recognizesAdjacentSkillsSeparatedByPunctuation() {
        Set<String> skills = SkillDictionary.scan("Java, PostgreSQL. Redis")
                .stream()
                .map(CanonicalSkill::normalizedName)
                .collect(Collectors.toSet());

        assertEquals(Set.of("java", "postgresql", "redis"), skills);
    }
}

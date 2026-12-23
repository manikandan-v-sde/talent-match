package com.talentmatch.resume;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResumeParserTest {

    private final ResumeParser parser = new ResumeParser();

    @Test
    void extractsOnlyFactsPresentInTheResume() {
        ParsedResume parsed = parser.parse("""
                Alex Rivera
                alex.rivera@example.com
                (415) 555-0134
                SUMMARY
                Backend engineer focused on Java services.
                EXPERIENCE
                Software Engineer at Example Corp
                2019 - 2024
                Built services with Java, Spring Boot, PostgreSQL, and Redis.
                EDUCATION
                B.S. Computer Science, State University, 2018
                SKILLS
                Java, Spring Boot, PostgreSQL, Redis, Docker, AWS
                CERTIFICATIONS
                AWS Certified Developer, 2023
                PROJECTS
                Billing Platform
                Invoice service using Java and PostgreSQL
                """);

        assertEquals("Alex Rivera", parsed.name());
        assertEquals("alex.rivera@example.com", parsed.email());
        assertEquals("(415) 555-0134", parsed.phone());
        assertEquals("Software Engineer", parsed.currentTitle());
        assertEquals(5.0d, parsed.yearsOfExperience());
        assertEquals("State University", parsed.education().get(0).institution());
        assertEquals(2018, parsed.education().get(0).endYear());
        assertEquals("AWS Certified Developer", parsed.certifications().get(0).name());
        assertEquals(2023, parsed.certifications().get(0).year());
        assertEquals("Billing Platform", parsed.projects().get(0).name());
        Set<String> skills = parsed.skills().stream().map(CanonicalSkill::normalizedName).collect(Collectors.toSet());
        assertTrue(skills.contains("java"));
        assertTrue(skills.contains("spring boot"));
        assertTrue(skills.contains("postgresql"));
        assertTrue(!skills.contains("cobol"));
    }

    @Test
    void leavesMissingFieldsEmpty() {
        ParsedResume parsed = parser.parse("SUMMARY\nInterested in building reliable services.\n");
        assertNull(parsed.name());
        assertNull(parsed.email());
        assertNull(parsed.phone());
        assertNull(parsed.yearsOfExperience());
        assertTrue(parsed.skills().isEmpty());
        assertTrue(parsed.experiences().isEmpty());
    }

    @Test
    void extractsAdjacentSkillsSeparatedByPunctuation() {
        ParsedResume parsed = parser.parse("SKILLS\nJava, PostgreSQL, Redis");

        Set<String> skills = parsed.skills().stream()
                .map(CanonicalSkill::normalizedName)
                .collect(Collectors.toSet());

        assertEquals(Set.of("java", "postgresql", "redis"), skills);
    }
}

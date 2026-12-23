package com.talentmatch.resume;

import com.talentmatch.candidate.SkillCategory;
import com.talentmatch.common.text.TextNormalizer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class SkillDictionary {

    private static final Map<String, CanonicalSkill> BY_ALIAS = new LinkedHashMap<>();
    private static final List<String> ALIASES_LONGEST_FIRST = new ArrayList<>();

    static {
        add(SkillCategory.LANGUAGE, "Java", "java");
        add(SkillCategory.LANGUAGE, "Python", "python");
        add(SkillCategory.LANGUAGE, "JavaScript", "javascript", "js");
        add(SkillCategory.LANGUAGE, "TypeScript", "typescript", "ts");
        add(SkillCategory.LANGUAGE, "Go", "go", "golang");
        add(SkillCategory.LANGUAGE, "Kotlin", "kotlin");
        add(SkillCategory.LANGUAGE, "SQL", "sql");
        add(SkillCategory.LANGUAGE, "C#", "csharp", "c#");
        add(SkillCategory.LANGUAGE, "C++", "cplusplus", "c++");
        add(SkillCategory.LANGUAGE, "Ruby", "ruby");
        add(SkillCategory.LANGUAGE, "Rust", "rust");
        add(SkillCategory.LANGUAGE, "Scala", "scala");
        add(SkillCategory.FRAMEWORK, "Spring Boot", "spring boot", "springboot");
        add(SkillCategory.FRAMEWORK, "Spring", "spring");
        add(SkillCategory.FRAMEWORK, "Hibernate", "hibernate");
        add(SkillCategory.FRAMEWORK, "React", "react", "reactjs");
        add(SkillCategory.FRAMEWORK, "Angular", "angular");
        add(SkillCategory.FRAMEWORK, "Vue", "vue", "vuejs");
        add(SkillCategory.FRAMEWORK, "Node.js", "node js", "nodejs", "node.js");
        add(SkillCategory.FRAMEWORK, "Django", "django");
        add(SkillCategory.FRAMEWORK, "Flask", "flask");
        add(SkillCategory.FRAMEWORK, "Express", "express", "expressjs");
        add(SkillCategory.DATABASE, "PostgreSQL", "postgresql", "postgres");
        add(SkillCategory.DATABASE, "MySQL", "mysql");
        add(SkillCategory.DATABASE, "MongoDB", "mongodb", "mongo");
        add(SkillCategory.DATABASE, "Redis", "redis");
        add(SkillCategory.DATABASE, "Elasticsearch", "elasticsearch", "elastic search");
        add(SkillCategory.DATABASE, "DynamoDB", "dynamodb");
        add(SkillCategory.CLOUD, "AWS", "aws", "amazon web services");
        add(SkillCategory.CLOUD, "Azure", "azure");
        add(SkillCategory.CLOUD, "GCP", "gcp", "google cloud");
        add(SkillCategory.TOOL, "Docker", "docker");
        add(SkillCategory.TOOL, "Kubernetes", "kubernetes", "k8s");
        add(SkillCategory.TOOL, "Terraform", "terraform");
        add(SkillCategory.TOOL, "Kafka", "kafka");
        add(SkillCategory.TOOL, "RabbitMQ", "rabbitmq");
        add(SkillCategory.TOOL, "Git", "git");
        add(SkillCategory.TOOL, "Linux", "linux");
        add(SkillCategory.TOOL, "Jenkins", "jenkins");
        add(SkillCategory.TOOL, "GitHub Actions", "github actions");
        add(SkillCategory.TOOL, "Maven", "maven");
        add(SkillCategory.TOOL, "Gradle", "gradle");
        add(SkillCategory.TOOL, "JUnit", "junit");
        add(SkillCategory.OTHER, "REST", "rest");
        add(SkillCategory.OTHER, "GraphQL", "graphql");
        add(SkillCategory.OTHER, "Microservices", "microservices");
        add(SkillCategory.OTHER, "CI/CD", "ci cd", "cicd");
        add(SkillCategory.LANGUAGE, "HTML", "html");
        add(SkillCategory.LANGUAGE, "CSS", "css");
        add(SkillCategory.TOOL, "Spark", "spark", "apache spark");
        add(SkillCategory.TOOL, "Airflow", "airflow");
        add(SkillCategory.TOOL, "Hadoop", "hadoop");
        add(SkillCategory.OTHER, "Machine Learning", "machine learning");
        add(SkillCategory.TOOL, "Pandas", "pandas");
        add(SkillCategory.OTHER, "OAuth", "oauth");
        add(SkillCategory.OTHER, "JWT", "jwt");
        add(SkillCategory.TOOL, "Figma", "figma");
        ALIASES_LONGEST_FIRST.sort((a, b) -> Integer.compare(b.length(), a.length()));
    }

    private SkillDictionary() {
    }

    private static void add(SkillCategory category, String display, String... aliases) {
        CanonicalSkill skill = new CanonicalSkill(TextNormalizer.skillKey(display), display, category);
        for (String alias : aliases) {
            String key = TextNormalizer.skillKey(alias);
            BY_ALIAS.put(key, skill);
            if (!ALIASES_LONGEST_FIRST.contains(key)) {
                ALIASES_LONGEST_FIRST.add(key);
            }
        }
        BY_ALIAS.put(skill.normalizedName(), skill);
        if (!ALIASES_LONGEST_FIRST.contains(skill.normalizedName())) {
            ALIASES_LONGEST_FIRST.add(skill.normalizedName());
        }
    }

    public static Optional<CanonicalSkill> normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_ALIAS.get(TextNormalizer.skillKey(raw)));
    }

    public static List<CanonicalSkill> scan(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String padded = " " + TextNormalizer.skillKey(text) + " ";
        boolean[] used = new boolean[padded.length()];
        Map<String, CanonicalSkill> found = new LinkedHashMap<>();
        for (String alias : ALIASES_LONGEST_FIRST) {
            String needle = " " + alias + " ";
            int from = 0;
            while (from < padded.length()) {
                int idx = padded.indexOf(needle, from);
                if (idx < 0) {
                    break;
                }
                int contentStart = idx + 1;
                int contentEnd = idx + needle.length() - 1;
                if (!overlaps(used, contentStart, contentEnd)) {
                    mark(used, contentStart, contentEnd);
                    CanonicalSkill skill = BY_ALIAS.get(alias);
                    found.putIfAbsent(skill.normalizedName(), skill);
                }
                from = idx + needle.length();
            }
        }
        return List.copyOf(found.values());
    }

    private static boolean overlaps(boolean[] used, int start, int end) {
        for (int i = start; i < end; i++) {
            if (used[i]) {
                return true;
            }
        }
        return false;
    }

    private static void mark(boolean[] used, int start, int end) {
        for (int i = start; i < end; i++) {
            used[i] = true;
        }
    }
}

package com.talentmatch.common.text;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Deterministic job-title synonyms. Unknown titles fall back to token overlap.
 */
public final class TitleDictionary {

    private record Family(String id, String seniority) {
    }

    private static final Map<String, Family> EXACT = new HashMap<>();

    static {
        family("software-engineer", "none",
                "software engineer", "software developer", "backend engineer", "backend developer",
                "backend software engineer", "java developer", "java engineer", "server engineer", "swe");
        family("software-engineer", "junior",
                "junior software engineer", "junior software developer", "junior backend engineer", "junior java developer");
        family("software-engineer", "senior",
                "senior software engineer", "senior software developer", "senior backend engineer",
                "senior java developer", "senior java engineer", "senior swe");
        family("software-engineer", "lead",
                "lead software engineer", "staff software engineer", "principal software engineer", "engineering lead");
        family("frontend-engineer", "none",
                "frontend engineer", "front end engineer", "frontend developer", "front end developer", "ui engineer");
        family("frontend-engineer", "senior", "senior frontend engineer", "senior front end engineer", "senior frontend developer");
        family("full-stack-engineer", "none",
                "full stack engineer", "fullstack engineer", "full stack developer", "fullstack developer");
        family("data-engineer", "none", "data engineer", "etl developer", "etl engineer", "analytics engineer");
        family("data-scientist", "none", "data scientist", "machine learning engineer", "ml engineer");
        family("devops-engineer", "none",
                "devops engineer", "site reliability engineer", "sre", "platform engineer", "infrastructure engineer");
        family("product-designer", "none", "product designer", "ux designer", "ui designer", "product design");
        family("engineering-manager", "none", "engineering manager", "software engineering manager");
        family("product-manager", "none", "product manager", "technical product manager");
        family("qa-engineer", "none", "qa engineer", "quality assurance engineer", "sdet", "test engineer", "software tester");
    }

    private TitleDictionary() {
    }

    public static String canonical(String raw) {
        String key = TextNormalizer.titleKey(raw);
        if (key.isEmpty()) {
            return "";
        }
        Family family = resolve(key);
        if (family == null) {
            return key;
        }
        String label = family.id.replace('-', ' ');
        if ("none".equals(family.seniority)) {
            return label;
        }
        return family.seniority + " " + label;
    }

    public static double similarity(String left, String right) {
        String a = TextNormalizer.titleKey(left);
        String b = TextNormalizer.titleKey(right);
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        if (a.equals(b)) {
            return 1;
        }
        Family fa = resolve(a);
        Family fb = resolve(b);
        if (fa != null && fb != null && fa.id.equals(fb.id)) {
            return fa.seniority.equals(fb.seniority) ? 1.0 : 0.72;
        }
        if (a.contains(b) || b.contains(a)) {
            return 0.8;
        }
        return jaccard(tokens(a), tokens(b));
    }

    private static Family resolve(String key) {
        Family direct = EXACT.get(key);
        if (direct != null) {
            return direct;
        }
        String stripped = key.replaceAll("\\b(senior|junior|lead|staff|principal)\\b", " ").replaceAll("\\s+", " ").trim();
        Family base = EXACT.get(stripped);
        if (base == null) {
            return null;
        }
        String seniority = "none";
        if (key.contains("senior")) {
            seniority = "senior";
        } else if (key.contains("junior")) {
            seniority = "junior";
        } else if (key.contains("lead") || key.contains("staff") || key.contains("principal")) {
            seniority = "lead";
        }
        return new Family(base.id, seniority);
    }

    private static void family(String id, String seniority, String... aliases) {
        for (String alias : aliases) {
            EXACT.put(TextNormalizer.titleKey(alias), new Family(id, seniority));
        }
    }

    private static Set<String> tokens(String value) {
        Set<String> tokens = new HashSet<>();
        for (String token : value.split(" ")) {
            if (!token.isBlank()) {
                tokens.add(token.toLowerCase(Locale.ROOT));
            }
        }
        return tokens;
    }

    private static double jaccard(Set<String> left, Set<String> right) {
        if (left.isEmpty() || right.isEmpty()) {
            return 0;
        }
        int intersection = 0;
        for (String token : left) {
            if (right.contains(token)) {
                intersection++;
            }
        }
        int union = left.size() + right.size() - intersection;
        return union == 0 ? 0 : (double) intersection / union;
    }
}

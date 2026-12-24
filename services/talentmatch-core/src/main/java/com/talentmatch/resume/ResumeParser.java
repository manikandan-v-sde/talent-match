package com.talentmatch.resume;

import com.talentmatch.common.text.TextNormalizer;

import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic resume parser. It returns only values that appear in the text.
 */
@Component
public class ResumeParser {

    private static final Pattern EMAIL = Pattern.compile("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", Pattern.CASE_INSENSITIVE);
    private static final Pattern PHONE = Pattern.compile("(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(\\d{3}\\)|\\d{3})[\\s.-]?\\d{3}[\\s.-]?\\d{4}");
    private static final Pattern RANGE = Pattern.compile("((?:19|20)\\d{2})\\s*(?:-|–|—|to)\\s*(present|current|now|(?:19|20)\\d{2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern YEARS_PHRASE = Pattern.compile("(\\d{1,2}(?:\\.\\d)?)\\s*\\+?\\s+years", Pattern.CASE_INSENSITIVE);
    private static final Pattern AT = Pattern.compile("^(.{2,80}?)\\s+at\\s+(.{2,80})$", Pattern.CASE_INSENSITIVE);
    private static final Pattern YEAR = Pattern.compile("\\b(19|20)\\d{2}\\b");

    public ParsedResume parse(String text) {
        String normalized = text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n');
        String email = first(EMAIL, normalized);
        String phone = first(PHONE, normalized);
        Map<String, List<String>> sections = splitSections(normalized);
        String summary = paragraph(sections.get("summary"));
        List<ParsedResume.ExperienceDraft> experiences = experiences(sections.getOrDefault("experience", List.of()));
        String currentTitle = experiences.isEmpty() ? null : experiences.get(0).title();
        List<String> previous = new ArrayList<>();
        for (int i = 1; i < experiences.size(); i++) {
            previous.add(experiences.get(i).title());
        }
        Double years = years(normalized, experiences);
        List<CanonicalSkill> skills = SkillDictionary.scan(normalized);
        return new ParsedResume(
                name(normalized, email),
                email,
                phone,
                summary,
                currentTitle,
                List.copyOf(previous),
                skills,
                years,
                education(sections.getOrDefault("education", List.of())),
                certifications(sections.getOrDefault("certifications", List.of())),
                projects(sections.getOrDefault("projects", List.of())),
                experiences
        );
    }

    private static String name(String text, String email) {
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.contains("@") || PHONE.matcher(line).find() || isHeader(headerKey(line))) {
                continue;
            }
            if (line.length() > 60 || line.chars().anyMatch(Character::isDigit)) {
                continue;
            }
            String[] words = line.split("\\s+");
            if (words.length >= 2 && words.length <= 4 && line.chars().allMatch(ch -> Character.isLetter(ch) || Character.isSpaceChar(ch) || ch == '-' || ch == '\'')) {
                return line;
            }
            break;
        }
        return null;
    }

    private static Map<String, List<String>> splitSections(String text) {
        Map<String, List<String>> sections = new LinkedHashMap<>();
        String current = "header";
        sections.put(current, new ArrayList<>());
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            String key = headerKey(line);
            if (isHeader(key)) {
                current = canonicalHeader(key);
                sections.computeIfAbsent(current, ignored -> new ArrayList<>());
                continue;
            }
            sections.computeIfAbsent(current, ignored -> new ArrayList<>()).add(line);
        }
        return sections;
    }

    private static boolean isHeader(String key) {
        return switch (key) {
            case "summary", "professional summary", "objective", "experience", "work experience",
                    "professional experience", "employment", "education", "skills", "technical skills",
                    "certifications", "certificates", "projects" -> true;
            default -> false;
        };
    }

    private static String canonicalHeader(String key) {
        return switch (key) {
            case "professional summary", "objective" -> "summary";
            case "work experience", "professional experience", "employment" -> "experience";
            case "technical skills" -> "skills";
            case "certificates" -> "certifications";
            default -> key;
        };
    }

    private static String headerKey(String line) {
        return line.toLowerCase(Locale.ROOT).replaceAll("[^a-z ]", "").replaceAll("\\s+", " ").trim();
    }

    private static String paragraph(List<String> lines) {
        if (lines == null) {
            return null;
        }
        String joined = String.join(" ", lines).replaceAll("\\s+", " ").trim();
        return TextNormalizer.blankToNull(TextNormalizer.clip(joined, 4000));
    }

    private static List<ParsedResume.ExperienceDraft> experiences(List<String> lines) {
        List<ParsedResume.ExperienceDraft> results = new ArrayList<>();
        String pendingTitle = null;
        String pendingCompany = null;
        List<String> description = new ArrayList<>();
        LocalDate start = null;
        LocalDate end = null;
        boolean current = false;
        boolean seenDate = false;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            Matcher range = RANGE.matcher(line);
            if (range.find()) {
                if (seenDate && pendingTitle != null) {
                    results.add(draft(pendingTitle, pendingCompany, start, end, current, description));
                    description = new ArrayList<>();
                    pendingTitle = null;
                    pendingCompany = null;
                }
                start = LocalDate.of(Integer.parseInt(range.group(1)), 1, 1);
                String endToken = range.group(2).toLowerCase(Locale.ROOT);
                current = endToken.equals("present") || endToken.equals("current") || endToken.equals("now");
                end = current ? null : LocalDate.of(Integer.parseInt(endToken), 1, 1);
                seenDate = true;
                continue;
            }
            Matcher at = AT.matcher(line);
            if (at.matches() || looksLikeTitle(line)) {
                if (pendingTitle != null && (seenDate || !description.isEmpty())) {
                    results.add(draft(pendingTitle, pendingCompany, start, end, current, description));
                    description = new ArrayList<>();
                    start = null;
                    end = null;
                    current = false;
                    seenDate = false;
                }
                if (at.matches()) {
                    pendingTitle = at.group(1).trim();
                    pendingCompany = at.group(2).trim();
                } else {
                    pendingTitle = line;
                    pendingCompany = null;
                }
                continue;
            }
            if (pendingTitle != null) {
                if (pendingCompany == null && line.length() <= 80 && !line.endsWith(".")) {
                    pendingCompany = line;
                } else {
                    description.add(line);
                }
            }
        }
        if (pendingTitle != null) {
            results.add(draft(pendingTitle, pendingCompany, start, end, current, description));
        }
        return List.copyOf(results);
    }

    private static ParsedResume.ExperienceDraft draft(String title, String company, LocalDate start, LocalDate end, boolean current, List<String> description) {
        String text = String.join(" ", description).replaceAll("\\s+", " ").trim();
        return new ParsedResume.ExperienceDraft(title, TextNormalizer.blankToNull(company), start, end, current, TextNormalizer.blankToNull(text));
    }

    private static boolean looksLikeTitle(String line) {
        if (line.length() > 80 || line.endsWith(".")) {
            return false;
        }
        String lower = line.toLowerCase(Locale.ROOT);
        return lower.contains("engineer") || lower.contains("developer") || lower.contains("manager")
                || lower.contains("analyst") || lower.contains("scientist") || lower.contains("designer")
                || lower.contains("architect") || lower.contains("consultant") || lower.contains("intern");
    }

    private static Double years(String text, List<ParsedResume.ExperienceDraft> experiences) {
        double months = 0;
        boolean found = false;
        int thisYear = Year.now().getValue();
        for (ParsedResume.ExperienceDraft experience : experiences) {
            if (experience.startDate() == null) {
                continue;
            }
            int endYear = experience.currentRole() || experience.endDate() == null ? thisYear : experience.endDate().getYear();
            int span = Math.max(0, endYear - experience.startDate().getYear());
            months += Math.min(span, 40);
            found = true;
        }
        if (found) {
            return Math.round(months * 10.0d) / 10.0d;
        }
        Matcher matcher = YEARS_PHRASE.matcher(text);
        if (matcher.find()) {
            return Double.valueOf(matcher.group(1));
        }
        return null;
    }

    private static List<ParsedResume.EducationDraft> education(List<String> lines) {
        List<ParsedResume.EducationDraft> results = new ArrayList<>();
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split(",");
            String degree = parts[0].trim();
            String institution = parts.length > 1 ? parts[1].trim() : null;
            String field = parts.length > 2 ? parts[2].trim() : null;
            if (field != null && field.matches(".*\\d{4}.*")) {
                field = null;
            }
            Integer start = null;
            Integer end = null;
            Matcher years = YEAR.matcher(line);
            if (years.find()) {
                end = Integer.valueOf(years.group());
            }
            results.add(new ParsedResume.EducationDraft(
                    TextNormalizer.clip(institution, 200),
                    TextNormalizer.clip(degree, 200),
                    TextNormalizer.clip(field, 200),
                    start,
                    end
            ));
        }
        return List.copyOf(results);
    }

    private static List<ParsedResume.CertificationDraft> certifications(List<String> lines) {
        List<ParsedResume.CertificationDraft> results = new ArrayList<>();
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            Integer year = null;
            Matcher years = YEAR.matcher(line);
            if (years.find()) {
                year = Integer.valueOf(years.group());
                line = (line.substring(0, years.start()) + line.substring(years.end())).replaceAll("[,\\s]+$", "").trim();
            }
            String issuer = null;
            String name = line;
            int comma = line.indexOf(',');
            if (comma > 0) {
                name = line.substring(0, comma).trim();
                issuer = line.substring(comma + 1).trim();
            }
            results.add(new ParsedResume.CertificationDraft(TextNormalizer.clip(name, 200), TextNormalizer.blankToNull(issuer), year));
        }
        return List.copyOf(results);
    }

    private static List<ParsedResume.ProjectDraft> projects(List<String> lines) {
        List<ParsedResume.ProjectDraft> results = new ArrayList<>();
        String name = null;
        List<String> description = new ArrayList<>();
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                if (name != null) {
                    results.add(project(name, description));
                    name = null;
                    description = new ArrayList<>();
                }
                continue;
            }
            if (name == null) {
                name = line;
            } else if (line.length() <= 80 && description.isEmpty() && !line.endsWith(".")) {
                description.add(line);
            } else {
                description.add(line);
            }
        }
        if (name != null) {
            results.add(project(name, description));
        }
        return List.copyOf(results);
    }

    private static ParsedResume.ProjectDraft project(String name, List<String> description) {
        String text = String.join(" ", description).replaceAll("\\s+", " ").trim();
        List<CanonicalSkill> skills = SkillDictionary.scan(name + " " + text);
        String technologies = skills.isEmpty() ? null : String.join(", ", skills.stream().map(CanonicalSkill::displayName).toList());
        return new ParsedResume.ProjectDraft(TextNormalizer.clip(name, 200), TextNormalizer.blankToNull(TextNormalizer.clip(text, 2000)), technologies);
    }

    private static String first(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group();
    }
}

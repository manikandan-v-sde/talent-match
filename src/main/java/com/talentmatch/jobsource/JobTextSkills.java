package com.talentmatch.jobsource;

import com.talentmatch.resume.CanonicalSkill;
import com.talentmatch.resume.SkillDictionary;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class JobTextSkills {

    private JobTextSkills() {
    }

    public static Split split(String description) {
        if (description == null || description.isBlank()) {
            return new Split(Set.of(), Set.of());
        }
        String lower = description.toLowerCase(Locale.ROOT);
        int preferredAt = indexOfAny(lower, "preferred qualifications", "nice to have", "bonus points", "preferred skills");
        String requiredText = preferredAt < 0 ? description : description.substring(0, preferredAt);
        String preferredText = preferredAt < 0 ? "" : description.substring(preferredAt);
        return new Split(keys(requiredText), keys(preferredText));
    }

    public static String plainText(String html) {
        if (html == null) {
            return "";
        }
        return html.replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</p>", "\n")
                .replaceAll("<[^>]+>", " ")
                .replace("&amp;", "&")
                .replace("&nbsp;", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static Set<String> keys(String text) {
        Set<String> keys = new LinkedHashSet<>();
        for (CanonicalSkill skill : SkillDictionary.scan(text)) {
            keys.add(skill.normalizedName());
        }
        return keys;
    }

    private static int indexOfAny(String haystack, String... needles) {
        int found = -1;
        for (String needle : needles) {
            int index = haystack.indexOf(needle);
            if (index >= 0 && (found < 0 || index < found)) {
                found = index;
            }
        }
        return found;
    }

    public record Split(Set<String> required, Set<String> preferred) {
        public List<String> requiredList() {
            return List.copyOf(required);
        }

        public List<String> preferredList() {
            return List.copyOf(preferred);
        }
    }
}

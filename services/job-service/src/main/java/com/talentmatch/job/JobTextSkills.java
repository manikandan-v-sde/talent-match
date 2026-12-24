package com.talentmatch.job;

import com.talentmatch.resume.CanonicalSkill;
import com.talentmatch.resume.SkillDictionary;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class JobTextSkills {

    private JobTextSkills() {
    }

    static Split split(String description) {
        if (description == null || description.isBlank()) {
            return new Split(List.of(), List.of());
        }
        String lower = description.toLowerCase(Locale.ROOT);
        int preferredAt = indexOfAny(lower, "preferred qualifications", "nice to have", "bonus points", "preferred skills");
        String requiredText = preferredAt < 0 ? description : description.substring(0, preferredAt);
        String preferredText = preferredAt < 0 ? "" : description.substring(preferredAt);
        return new Split(skills(requiredText), skills(preferredText));
    }

    static String plainText(String html) {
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

    private static List<String> skills(String text) {
        Set<String> keys = new LinkedHashSet<>();
        for (CanonicalSkill skill : SkillDictionary.scan(text)) {
            keys.add(skill.displayName());
        }
        return List.copyOf(keys);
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

    record Split(List<String> required, List<String> preferred) {
    }
}

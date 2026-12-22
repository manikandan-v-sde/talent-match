package com.talentmatch.common.text;

import java.util.Locale;

public final class TextNormalizer {

    private TextNormalizer() {
    }

    public static String skillKey(String raw) {
        if (raw == null) {
            return "";
        }
        String lowered = raw.toLowerCase(Locale.ROOT).replace("c++", "cplusplus").replace("c#", "csharp");
        return lowered.replaceAll("[^a-z0-9+]+", " ").replaceAll("\\s+", " ").trim();
    }

    public static String titleKey(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9+# ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    public static String companyKey(String raw) {
        String key = titleKey(raw);
        key = key.replaceAll("\\b(incorporated|corporation|company|inc|llc|ltd|corp|co|gmbh|plc)\\b", " ");
        return key.replaceAll("\\s+", " ").trim();
    }

    public static String locationKey(String raw) {
        return titleKey(raw);
    }

    public static String urlKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String url = raw.trim().toLowerCase(Locale.ROOT);
        int query = url.indexOf('?');
        if (query >= 0) {
            url = url.substring(0, query);
        }
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    public static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String clip(String value, int max) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= max) {
            return trimmed;
        }
        return trimmed.substring(0, max);
    }
}

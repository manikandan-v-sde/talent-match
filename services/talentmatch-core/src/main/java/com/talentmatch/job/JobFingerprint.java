package com.talentmatch.job;

import com.talentmatch.common.text.TextNormalizer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class JobFingerprint {

    private JobFingerprint() {
    }

    public static String hash(String company, String title, String location) {
        String value = TextNormalizer.companyKey(company) + "|"
                + TextNormalizer.titleKey(title) + "|"
                + TextNormalizer.locationKey(location);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not calculate job fingerprint", ex);
        }
    }

    public static boolean complete(String company, String title, String location) {
        return !TextNormalizer.companyKey(company).isBlank()
                && !TextNormalizer.titleKey(title).isBlank()
                && !TextNormalizer.locationKey(location).isBlank();
    }

    public static String urlKey(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        return TextNormalizer.urlKey(url);
    }
}

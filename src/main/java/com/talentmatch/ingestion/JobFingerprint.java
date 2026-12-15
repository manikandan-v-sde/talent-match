package com.talentmatch.ingestion;

import com.talentmatch.common.security.Digests;
import com.talentmatch.common.text.TextNormalizer;

import java.util.Optional;
import java.util.UUID;

public final class JobFingerprint {

    private JobFingerprint() {
    }

    public static String hash(String company, String title, String location) {
        return Digests.sha256(TextNormalizer.companyKey(company) + "|" + TextNormalizer.titleKey(title) + "|" + TextNormalizer.locationKey(location));
    }

    public static boolean complete(String company, String title, String location) {
        return !TextNormalizer.companyKey(company).isBlank()
                && !TextNormalizer.titleKey(title).isBlank()
                && !TextNormalizer.locationKey(location).isBlank();
    }

    public enum Kind {
        NEW,
        SAME_POSTING,
        SAME_URL,
        SAME_FINGERPRINT
    }

    public record Decision(Kind kind, UUID existingId) {
    }

    public record Existing(UUID id, String sourceCode, String externalId, String normalizedUrl, String contentHash) {
    }

    public static Decision classify(String sourceCode, String externalId, String normalizedUrl, String contentHash, boolean fingerprintComplete, java.util.List<Existing> existing) {
        for (Existing row : existing) {
            if (sourceCode.equals(row.sourceCode) && externalId.equals(row.externalId)) {
                return new Decision(Kind.SAME_POSTING, row.id);
            }
        }
        if (normalizedUrl != null && !normalizedUrl.isBlank()) {
            for (Existing row : existing) {
                if (normalizedUrl.equals(row.normalizedUrl)) {
                    return new Decision(Kind.SAME_URL, row.id);
                }
            }
        }
        if (fingerprintComplete) {
            for (Existing row : existing) {
                if (contentHash.equals(row.contentHash)) {
                    return new Decision(Kind.SAME_FINGERPRINT, row.id);
                }
            }
        }
        return new Decision(Kind.NEW, null);
    }

    public static Optional<String> blank(String value) {
        return Optional.ofNullable(TextNormalizer.blankToNull(value));
    }
}

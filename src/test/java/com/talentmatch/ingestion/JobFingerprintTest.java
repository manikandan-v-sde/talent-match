package com.talentmatch.ingestion;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class JobFingerprintTest {

    @Test
    void classifiesExternalIdUrlAndFingerprintWithoutMergingDifferentRoles() {
        UUID existingId = UUID.randomUUID();
        String hash = JobFingerprint.hash("Northwind Labs", "Backend Engineer", "Remote");
        JobFingerprint.Existing existing = new JobFingerprint.Existing(existingId, "SAMPLE", "sample-1", "https://example.com/jobs/1", hash);

        assertEquals(JobFingerprint.Kind.SAME_POSTING, JobFingerprint.classify("SAMPLE", "sample-1", "https://other.example/job", hash, true, List.of(existing)).kind());
        assertEquals(existingId, JobFingerprint.classify("GREENHOUSE", "other", "https://example.com/jobs/1", "different", true, List.of(existing)).existingId());
        assertEquals(JobFingerprint.Kind.SAME_URL, JobFingerprint.classify("GREENHOUSE", "other", "https://example.com/jobs/1", "different", true, List.of(existing)).kind());
        assertEquals(JobFingerprint.Kind.SAME_FINGERPRINT, JobFingerprint.classify("LEVER", "other", "", hash, true, List.of(existing)).kind());
        assertEquals(JobFingerprint.Kind.NEW, JobFingerprint.classify("LEVER", "other", "https://example.com/jobs/2", JobFingerprint.hash("Other Co", "Designer", "Austin"), true, List.of(existing)).kind());
        assertFalse(JobFingerprint.complete("Northwind", "Engineer", " "));
    }
}

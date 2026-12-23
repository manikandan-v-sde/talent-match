package com.talentmatch.job;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JobFingerprintTest {

    @Test
    void normalizesCompanyTitleAndLocation() {
        String first = JobFingerprint.hash("Northwind Labs Inc.", "Backend Software Engineer", "Remote");
        String second = JobFingerprint.hash("Northwind Labs", "Backend  Software Engineer", "remote");

        assertEquals(first, second);
        assertTrue(JobFingerprint.complete("Northwind Labs", "Backend Engineer", "Remote"));
    }
}

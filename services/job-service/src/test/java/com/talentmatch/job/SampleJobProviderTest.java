package com.talentmatch.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SampleJobProviderTest {

    @Test
    void loadsLabeledSyntheticJobs() {
        SampleJobProvider provider = new SampleJobProvider(new ObjectMapper());

        List<RawJob> jobs = provider.fetch();

        assertFalse(jobs.isEmpty());
        assertTrue(jobs.stream().allMatch(job ->
                job.description() == null || job.description().startsWith("[SAMPLE DATA]")));
    }
}

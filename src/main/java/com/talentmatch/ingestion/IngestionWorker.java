package com.talentmatch.ingestion;

import com.talentmatch.jobsource.JobSourceProvider;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class IngestionWorker {

    private final JobIngestionService ingestion;

    public IngestionWorker(JobIngestionService ingestion) {
        this.ingestion = ingestion;
    }

    @Async("applicationTaskExecutor")
    public void ingestAsync(List<JobSourceProvider> providers) {
        ingestion.ingestEnabled(providers);
    }
}

package com.talentmatch.ingestion;

import com.talentmatch.configuration.TalentMatchProperties;
import com.talentmatch.jobsource.JobSourceProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(10)
public class IngestionCoordinator implements ApplicationRunner {

    private final List<JobSourceProvider> providers;
    private final JobIngestionService ingestion;
    private final TalentMatchProperties properties;
    private final IngestionWorker worker;

    public IngestionCoordinator(List<JobSourceProvider> providers, JobIngestionService ingestion,
                                TalentMatchProperties properties, IngestionWorker worker) {
        this.providers = providers;
        this.ingestion = ingestion;
        this.properties = properties;
        this.worker = worker;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.ingestion().sampleOnStartup()) {
            return;
        }
        providers.stream()
                .filter(provider -> "SAMPLE".equals(provider.code()) && provider.enabled())
                .findFirst()
                .ifPresent(ingestion::ingest);
    }

    @Scheduled(cron = "${talentmatch.ingestion.cron}")
    public void scheduled() {
        if (!properties.ingestion().scheduled()) {
            return;
        }
        refreshAll();
    }

    public List<JobIngestionRun> refreshAll() {
        if (properties.ingestion().async()) {
            worker.ingestAsync(providers);
            return List.of();
        }
        return ingestion.ingestEnabled(providers);
    }

    public List<JobSourceProvider> providers() {
        return providers;
    }
}

package com.talentmatch.job;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class SampleCatalogInitializer implements ApplicationRunner {

    private final JobService jobs;

    SampleCatalogInitializer(JobService jobs) {
        this.jobs = jobs;
    }

    @Override
    public void run(ApplicationArguments args) {
        jobs.refreshSample();
    }
}

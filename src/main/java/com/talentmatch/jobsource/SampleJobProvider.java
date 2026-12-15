package com.talentmatch.jobsource;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.configuration.TalentMatchProperties;
import com.talentmatch.job.RemoteStatus;
import com.talentmatch.preferences.EmploymentType;
import com.talentmatch.preferences.ExperienceLevel;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Component
public class SampleJobProvider implements JobSourceProvider {

    private final TalentMatchProperties properties;
    private final ObjectMapper objectMapper;

    public SampleJobProvider(TalentMatchProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public String code() {
        return "SAMPLE";
    }

    @Override
    public boolean enabled() {
        return properties.providers().sample().enabled();
    }

    @Override
    public boolean fullSnapshot() {
        return true;
    }

    @Override
    public List<RawJob> fetch() {
        try (InputStream input = new ClassPathResource("sample-jobs.json").getInputStream()) {
            SampleJob[] jobs = objectMapper.readValue(input, SampleJob[].class);
            List<RawJob> raw = new ArrayList<>();
            Instant now = Instant.now();
            for (SampleJob job : jobs) {
                raw.add(new RawJob(
                        job.externalId,
                        job.title,
                        job.company,
                        job.description,
                        job.requiredSkills == null ? List.of() : job.requiredSkills,
                        job.preferredSkills == null ? List.of() : job.preferredSkills,
                        job.location,
                        job.employmentType,
                        job.experienceLevel,
                        job.minYears,
                        job.maxYears,
                        job.salaryMin,
                        job.salaryMax,
                        job.currency,
                        job.remoteStatus,
                        now.minus(job.postedDaysAgo, ChronoUnit.DAYS),
                        job.expiresInDays == null ? null : now.plus(job.expiresInDays, ChronoUnit.DAYS),
                        job.applicationUrl
                ));
            }
            return List.copyOf(raw);
        } catch (IOException ex) {
            throw new IllegalStateException("Sample job dataset could not be read", ex);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private static final class SampleJob {
        public String externalId;
        public String title;
        public String company;
        public String description;
        public List<String> requiredSkills;
        public List<String> preferredSkills;
        public String location;
        public EmploymentType employmentType;
        public ExperienceLevel experienceLevel;
        public Double minYears;
        public Double maxYears;
        public Integer salaryMin;
        public Integer salaryMax;
        public String currency;
        public RemoteStatus remoteStatus;
        public String applicationUrl;
        public long postedDaysAgo;
        public Long expiresInDays;
    }
}

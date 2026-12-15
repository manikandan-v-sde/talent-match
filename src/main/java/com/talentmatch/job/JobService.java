package com.talentmatch.job;

import com.talentmatch.common.api.PageResponse;
import com.talentmatch.common.exception.ApiException;
import com.talentmatch.configuration.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class JobService {

    private final JobRepository jobs;

    public JobService(JobRepository jobs) {
        this.jobs = jobs;
    }

    @Transactional(readOnly = true)
    public PageResponse<JobResponse> search(String query, String location, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        var result = jobs.search(query == null ? "" : query.trim(), location == null ? "" : location.trim(), Instant.now(),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "postedAt")));
        return PageResponse.from(result.map(JobResponse::summary));
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.JOBS, key = "#id")
    public JobResponse get(UUID id) {
        Job job = jobs.findWithDetailsById(id).orElseThrow(() -> ApiException.notFound("Job was not found"));
        return JobResponse.detail(job);
    }
}

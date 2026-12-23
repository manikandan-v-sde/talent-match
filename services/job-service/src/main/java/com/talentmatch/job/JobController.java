package com.talentmatch.job;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobs;

    public JobController(JobService jobs) {
        this.jobs = jobs;
    }

    @GetMapping
    public Page<JobService.JobResponse> search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String location,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return jobs.search(query, location, pageable);
    }

    @GetMapping("/{jobId}")
    public JobService.JobResponse get(@PathVariable UUID jobId) {
        return jobs.get(jobId);
    }

    @PostMapping("/refresh/sample")
    @ResponseStatus(HttpStatus.OK)
    @PreAuthorize("hasAnyRole('ADMIN', 'SERVICE')")
    public JobService.RefreshResponse refreshSample() {
        return jobs.refreshSample();
    }

    @PostMapping("/refresh")
    @PreAuthorize("hasAnyRole('ADMIN', 'SERVICE')")
    public java.util.List<JobService.ProviderRefreshResponse> refreshEnabledProviders() {
        return jobs.refreshEnabledProviders();
    }
}

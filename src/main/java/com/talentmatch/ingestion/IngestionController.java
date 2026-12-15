package com.talentmatch.ingestion;

import com.talentmatch.common.api.PageResponse;
import com.talentmatch.jobsource.JobSourceProvider;
import com.talentmatch.jobsource.JobSourceRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/admin/ingestion")
public class IngestionController {

    private final IngestionCoordinator coordinator;
    private final JobIngestionRunRepository runs;
    private final JobSourceRepository sources;

    public IngestionController(IngestionCoordinator coordinator, JobIngestionRunRepository runs, JobSourceRepository sources) {
        this.coordinator = coordinator;
        this.runs = runs;
        this.sources = sources;
    }

    @PostMapping("/refresh")
    public List<RunResponse> refresh() {
        return coordinator.refreshAll().stream().map(RunResponse::from).toList();
    }

    @GetMapping("/runs")
    public PageResponse<RunResponse> runs(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        var result = runs.findAllByOrderByStartedAtDesc(PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50)));
        return PageResponse.from(result.map(RunResponse::from));
    }

    @GetMapping("/providers")
    public List<ProviderResponse> providers() {
        return sources.findAll().stream().map(source -> {
            boolean configured = coordinator.providers().stream()
                    .filter(provider -> provider.code().equals(source.getCode()))
                    .findFirst()
                    .map(JobSourceProvider::enabled)
                    .orElse(false);
            return new ProviderResponse(source.getCode(), source.getName(), configured, source.getLastStatus(), source.getLastError(), source.getLastSuccessAt());
        }).toList();
    }

    public record RunResponse(java.util.UUID id, String source, String status, Instant startedAt, Instant finishedAt,
                              int fetched, int inserted, int updated, int duplicates, String error) {
        static RunResponse from(JobIngestionRun run) {
            return new RunResponse(run.getId(), run.getSourceCode(), run.getStatus().name(), run.getStartedAt(), run.getFinishedAt(),
                    run.getFetchedCount(), run.getInsertedCount(), run.getUpdatedCount(), run.getDuplicateCount(), run.getErrorMessage());
        }
    }

    public record ProviderResponse(String code, String name, boolean configured, String lastStatus, String lastError, Instant lastSuccessAt) {
    }
}

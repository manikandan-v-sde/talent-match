package com.talentmatch.savedjob;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/saved-jobs")
public class SavedJobController {

    private final SavedJobService savedJobs;

    public SavedJobController(SavedJobService savedJobs) {
        this.savedJobs = savedJobs;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SavedJobService.SavedJobResponse save(@Valid @RequestBody SavedJobService.SaveJobRequest request) {
        return savedJobs.save(request.jobId());
    }

    @GetMapping
    public List<SavedJobService.SavedJobResponse> list() {
        return savedJobs.list();
    }

    @DeleteMapping("/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID jobId) {
        savedJobs.remove(jobId);
    }
}

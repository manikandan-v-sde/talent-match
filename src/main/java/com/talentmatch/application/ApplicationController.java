package com.talentmatch.application;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applications;

    public ApplicationController(ApplicationService applications) {
        this.applications = applications;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationService.ApplicationResponse apply(@Valid @RequestBody ApplicationService.ApplyRequest request) {
        return applications.markApplied(request.jobId(), request.notes());
    }

    @PatchMapping("/{id}")
    public ApplicationService.ApplicationResponse update(@PathVariable UUID id, @Valid @RequestBody ApplicationService.UpdateApplicationRequest request) {
        return applications.update(id, request.status(), request.notes());
    }

    @GetMapping
    public List<ApplicationService.ApplicationResponse> history() {
        return applications.history();
    }
}

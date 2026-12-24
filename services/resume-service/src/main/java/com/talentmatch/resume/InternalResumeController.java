package com.talentmatch.resume;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
class InternalResumeController {

    private final ResumeService resumes;

    InternalResumeController(ResumeService resumes) {
        this.resumes = resumes;
    }

    @GetMapping("/internal/users/{userId}/latest-parsed-resume")
    ResponseEntity<ParsedResume> latestParsed(@PathVariable UUID userId) {
        var parsed = resumes.latestParsed(userId);
        return parsed.isPresent() ? ResponseEntity.ok(parsed.get()) : ResponseEntity.noContent().build();
    }
}

package com.talentmatch.resume;

import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ResumeParseWorker {

    private final ResumeService resumes;

    public ResumeParseWorker(@Lazy ResumeService resumes) {
        this.resumes = resumes;
    }

    @Async("applicationTaskExecutor")
    public void parseAsync(UUID resumeId) {
        resumes.parseNow(resumeId);
    }
}

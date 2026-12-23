package com.talentmatch.resume;

import com.talentmatch.security.AccessTokens;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeService resumes;

    public ResumeController(ResumeService resumes) {
        this.resumes = resumes;
    }

    @PostMapping(consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeService.ResumeResponse upload(
            @AuthenticationPrincipal AccessTokens.Access access,
            @RequestPart("file") MultipartFile file
    ) {
        return resumes.upload(access.userId(), file);
    }

    @GetMapping("/{resumeId}")
    public ResumeService.ResumeResponse get(
            @AuthenticationPrincipal AccessTokens.Access access,
            @PathVariable UUID resumeId
    ) {
        return resumes.get(access.userId(), resumeId);
    }

}

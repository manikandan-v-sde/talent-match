package com.talentmatch.resume;

import com.talentmatch.candidate.CandidateService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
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

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeService.ResumeResponse upload(@RequestPart("file") MultipartFile file) {
        return resumes.upload(file);
    }

    @GetMapping("/current")
    public ResumeService.ResumeResponse current() {
        return resumes.current();
    }

    @GetMapping("/current/parsed")
    public CandidateService.ProfileResponse parsed() {
        return resumes.parsed();
    }

    @GetMapping("/{id}")
    public ResumeService.ResumeResponse status(@PathVariable UUID id) {
        return resumes.status(id);
    }

    @PostMapping("/{id}/retry")
    public ResumeService.ResumeResponse retry(@PathVariable UUID id) {
        return resumes.retry(id);
    }

    @DeleteMapping("/current")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete() {
        resumes.deleteCurrent();
    }
}

package com.talentmatch.resume;

import com.talentmatch.candidate.CandidateProfile;
import com.talentmatch.candidate.CandidateService;
import com.talentmatch.common.exception.ApiException;
import com.talentmatch.common.text.TextNormalizer;
import com.talentmatch.configuration.TalentMatchProperties;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

@Service
public class ResumeService {

    private final ResumeRepository resumes;
    private final CandidateService candidates;
    private final ResumeStorage storage;
    private final DocumentTextExtractor extractor;
    private final ResumeParser parser;
    private final ResumeParseWorker worker;
    private final TalentMatchProperties properties;
    private final MeterRegistry meterRegistry;
    private final TransactionTemplate transactions;

    public ResumeService(ResumeRepository resumes, CandidateService candidates, ResumeStorage storage,
                         DocumentTextExtractor extractor, ResumeParser parser, @Lazy ResumeParseWorker worker,
                         TalentMatchProperties properties, MeterRegistry meterRegistry,
                         PlatformTransactionManager transactionManager) {
        this.resumes = resumes;
        this.candidates = candidates;
        this.storage = storage;
        this.extractor = extractor;
        this.parser = parser;
        this.worker = worker;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public ResumeResponse upload(MultipartFile file) {
        UUID resumeId = transactions.execute(status -> store(file));
        if (properties.resume().async()) {
            worker.parseAsync(resumeId);
        } else {
            parseNow(resumeId);
        }
        return transactions.execute(status -> ResumeResponse.from(resumes.findById(resumeId).orElseThrow()));
    }

    public void parseNow(UUID resumeId) {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            Extracted extracted = transactions.execute(status -> prepare(resumeId));
            if (extracted == null) {
                return;
            }
            String text;
            try {
                text = extractor.extract(extracted.path(), extracted.mime(), properties.resume().maxPdfPages(), properties.resume().maxDocxParagraphs());
            } catch (RuntimeException ex) {
                markFailed(resumeId, ex.getMessage());
                return;
            }
            if (text == null || text.isBlank()) {
                markFailed(resumeId, "No text could be extracted");
                return;
            }
            ParsedResume parsed = parser.parse(text);
            transactions.executeWithoutResult(status -> apply(resumeId, parsed));
        } finally {
            sample.stop(meterRegistry.timer("talentmatch.resume.parse"));
        }
    }

    public ResumeResponse retry(UUID resumeId) {
        transactions.executeWithoutResult(status -> {
            Resume resume = owned(resumeId);
            if (resume.getStatus() != ResumeStatus.FAILED) {
                throw ApiException.badRequest("Only a failed resume can be retried");
            }
            if (resume.getAttemptCount() >= 3) {
                throw ApiException.badRequest("Resume parsing retry limit reached");
            }
            resume.setStatus(ResumeStatus.PENDING);
            resume.setErrorMessage(null);
        });
        if (properties.resume().async()) {
            worker.parseAsync(resumeId);
        } else {
            parseNow(resumeId);
        }
        return transactions.execute(status -> ResumeResponse.from(owned(resumeId)));
    }

    public ResumeResponse current() {
        return transactions.execute(status -> ResumeResponse.from(currentResume()));
    }

    public ResumeResponse status(UUID resumeId) {
        return transactions.execute(status -> ResumeResponse.from(owned(resumeId)));
    }

    public CandidateService.ProfileResponse parsed() {
        return transactions.execute(status -> {
            currentResume();
            return candidates.get();
        });
    }

    public void deleteCurrent() {
        transactions.executeWithoutResult(status -> {
            Resume resume = currentResume();
            storage.deleteQuietly(resume.getStoredPath());
            resumes.delete(resume);
        });
    }

    public void markFailed(UUID resumeId, String message) {
        transactions.executeWithoutResult(status -> {
            Resume resume = resumes.findById(resumeId).orElse(null);
            if (resume == null) {
                return;
            }
            resume.incrementAttempt();
            resume.setStatus(ResumeStatus.FAILED);
            resume.setErrorMessage(TextNormalizer.clip(message == null ? "Resume parsing failed" : message, 500));
        });
    }

    private UUID store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("A resume file is required");
        }
        if (file.getSize() > properties.resume().maxBytes()) {
            throw ApiException.badRequest("File exceeds the 5 MB upload limit");
        }
        String original = file.getOriginalFilename() == null ? "resume" : Path.of(file.getOriginalFilename()).getFileName().toString();
        if (!DocumentTextExtractor.allowedName(original)) {
            throw ApiException.badRequest("Only PDF and DOCX resumes are accepted");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("The uploaded file could not be read");
        }
        if (bytes.length > properties.resume().maxBytes()) {
            throw ApiException.badRequest("File exceeds the 5 MB upload limit");
        }
        CandidateProfile profile = candidates.requireProfile();
        UUID id = UUID.randomUUID();
        Path stored = storage.save(id, extension(original), bytes);
        String mime;
        try {
            mime = extractor.detectMime(stored, original);
        } catch (RuntimeException ex) {
            storage.deleteQuietly(stored.toString());
            throw ex;
        }
        for (Resume existing : resumes.findByCandidateIdAndStatusNotOrderByCreatedAtDesc(profile.getId(), ResumeStatus.REPLACED)) {
            existing.setStatus(ResumeStatus.REPLACED);
            storage.deleteQuietly(existing.getStoredPath());
        }
        Resume resume = resumes.save(Resume.pending(profile, TextNormalizer.clip(original, 255), stored.toString(), mime, bytes.length));
        return resume.getId();
    }

    private Extracted prepare(UUID resumeId) {
        Resume resume = resumes.findById(resumeId).orElseThrow(() -> ApiException.notFound("Resume was not found"));
        if (resume.getAttemptCount() >= 3) {
            resume.setStatus(ResumeStatus.FAILED);
            resume.setErrorMessage("Resume parsing retry limit reached");
            return null;
        }
        resume.setStatus(ResumeStatus.PROCESSING);
        return new Extracted(Path.of(resume.getStoredPath()), resume.getContentType());
    }

    private void apply(UUID resumeId, ParsedResume parsed) {
        Resume resume = resumes.findById(resumeId).orElseThrow();
        resume.incrementAttempt();
        candidates.applyParsed(resume.getCandidate(), parsed, resume.getCandidate().getUser());
        resume.setStatus(ResumeStatus.COMPLETED);
        resume.setErrorMessage(null);
    }

    private Resume currentResume() {
        CandidateProfile profile = candidates.requireProfile();
        return resumes.findByCandidateIdAndStatusNotOrderByCreatedAtDesc(profile.getId(), ResumeStatus.REPLACED)
                .stream()
                .findFirst()
                .orElseThrow(() -> ApiException.notFound("No resume has been uploaded"));
    }

    private Resume owned(UUID resumeId) {
        CandidateProfile profile = candidates.requireProfile();
        return resumes.findByIdAndCandidateId(resumeId, profile.getId())
                .orElseThrow(() -> ApiException.notFound("Resume was not found"));
    }

    private static String extension(String name) {
        if (name.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            return ".pdf";
        }
        return ".docx";
    }

    private record Extracted(Path path, String mime) {
    }

    public record ResumeResponse(UUID id, String filename, String contentType, long sizeBytes, ResumeStatus status, String errorMessage, int attemptCount) {
        static ResumeResponse from(Resume resume) {
            return new ResumeResponse(resume.getId(), resume.getOriginalFilename(), resume.getContentType(), resume.getSizeBytes(),
                    resume.getStatus(), resume.getErrorMessage(), resume.getAttemptCount());
        }
    }
}

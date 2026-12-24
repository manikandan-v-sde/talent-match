package com.talentmatch.resume;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.talentmatch.resume.ParsedResume;
import com.talentmatch.security.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class ResumeService {

    private static final Logger log = LoggerFactory.getLogger(ResumeService.class);
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private final ResumeRepository resumes;
    private final DocumentTextExtractor extractor;
    private final ResumeParser parser;
    private final ObjectMapper objectMapper;
    private final Path storageDir;

    public ResumeService(ResumeRepository resumes, DocumentTextExtractor extractor, ResumeParser parser,
                         ObjectMapper objectMapper,
                         @Value("${talentmatch.resume.storage-dir:${java.io.tmpdir}/talentmatch-resumes}") String storageDir) {
        this.resumes = resumes;
        this.extractor = extractor;
        this.parser = parser;
        this.objectMapper = objectMapper;
        this.storageDir = Path.of(storageDir);
    }

    @Transactional
    public ResumeResponse upload(UUID userId, MultipartFile file) {
        validate(file);
        String originalName = file.getOriginalFilename() == null ? "resume" : Path.of(file.getOriginalFilename()).getFileName().toString();
        if (!DocumentTextExtractor.allowedName(originalName)) {
            throw ApiException.badRequest("Only PDF and DOCX resumes are accepted");
        }

        UUID resumeId = UUID.randomUUID();
        String extension = originalName.toLowerCase(Locale.ROOT).endsWith(".pdf") ? ".pdf" : ".docx";
        try {
            Files.createDirectories(storageDir);
            Path stored = storageDir.resolve(resumeId + extension);
            file.transferTo(stored);

            String mime = extractor.detectMime(stored, originalName);
            ResumeEntity resume = resumes.save(ResumeEntity.pending(userId, clip(originalName, 255), mime, file.getSize()));
            try {
                String text = extractor.extract(stored, mime);
                if (text == null || text.isBlank()) {
                    resume.fail("No text could be extracted");
                    return ResumeResponse.from(resume);
                }
                ParsedResume parsed = parser.parse(text);
                resume.complete(objectMapper.writeValueAsString(parsed));
                return ResumeResponse.from(resume);
            } catch (ApiException ex) {
                resume.fail(ex.getMessage());
                return ResumeResponse.from(resume);
            } catch (Exception ex) {
                resume.fail("Resume parsing failed");
                return ResumeResponse.from(resume);
            }
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Resume upload failed ({})", ex.getClass().getSimpleName(), ex);
            throw ApiException.unavailable("Resume upload could not be completed");
        }
    }

    @Transactional(readOnly = true)
    public ResumeResponse get(UUID userId, UUID resumeId) {
        ResumeEntity resume = resumes.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> ApiException.notFound("Resume was not found"));
        return ResumeResponse.from(resume);
    }

    @Transactional(readOnly = true)
    public Optional<ParsedResume> latestParsed(UUID userId) {
        return resumes.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, "COMPLETED")
                .map(resume -> {
                    try {
                        return objectMapper.readValue(resume.getParsedJson(), ParsedResume.class);
                    } catch (Exception ex) {
                        throw new IllegalStateException("Stored parsed resume is invalid", ex);
                    }
                });
    }

    private static void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("A resume file is required");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("File exceeds the 5 MB upload limit");
        }
    }

    private static String clip(String value, int max) {
        return value == null ? null : (value.length() <= max ? value : value.substring(0, max));
    }

    public record ResumeResponse(UUID id, String filename, String contentType, long sizeBytes,
                                 String status, String parsedJson, String errorMessage) {
        static ResumeResponse from(ResumeEntity resume) {
            return new ResumeResponse(
                    resume.getId(),
                    resume.getOriginalFilename(),
                    resume.getContentType(),
                    resume.getSizeBytes(),
                    resume.getStatus(),
                    resume.getParsedJson(),
                    resume.getErrorMessage()
            );
        }
    }
}

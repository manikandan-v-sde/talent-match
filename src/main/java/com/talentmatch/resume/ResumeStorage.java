package com.talentmatch.resume;

import com.talentmatch.common.exception.ApiException;
import com.talentmatch.configuration.TalentMatchProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
public class ResumeStorage {

    private static final Logger log = LoggerFactory.getLogger(ResumeStorage.class);
    private final Path root;

    public ResumeStorage(TalentMatchProperties properties) {
        this.root = Path.of(properties.resume().storageDir()).toAbsolutePath().normalize();
    }

    public Path save(UUID id, String extension, byte[] bytes) {
        try {
            Files.createDirectories(root);
            Path target = root.resolve(id + extension).normalize();
            if (!target.startsWith(root)) {
                throw ApiException.badRequest("Invalid resume path");
            }
            Files.write(target, bytes);
            return target;
        } catch (IOException ex) {
            throw ApiException.badRequest("The resume could not be stored");
        }
    }

    public void deleteQuietly(String storedPath) {
        if (storedPath == null || storedPath.isBlank()) {
            return;
        }
        Path path = Path.of(storedPath).toAbsolutePath().normalize();
        if (!path.startsWith(root)) {
            log.warn("Skipped deleting a resume path outside the storage directory");
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            log.warn("Could not delete stored resume file");
        }
    }
}

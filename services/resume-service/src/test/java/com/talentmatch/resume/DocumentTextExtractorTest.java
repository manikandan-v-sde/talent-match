package com.talentmatch.resume;

import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentTextExtractorTest {

    @TempDir
    Path tempDir;

    @Test
    void extractsTextFromValidDocx() throws Exception {
        Path file = tempDir.resolve("resume.docx");
        try (XWPFDocument document = new XWPFDocument()) {
            document.createParagraph().createRun().setText("Java Backend Engineer");
            document.createParagraph().createRun().setText("Experience with Spring Boot and PostgreSQL");
            document.write(Files.newOutputStream(file));
        }

        DocumentTextExtractor extractor = new DocumentTextExtractor();

        assertEquals(DocumentTextExtractor.DOCX, extractor.detectMime(file, "resume.docx"));
        assertTrue(extractor.extract(file, DocumentTextExtractor.DOCX).contains("Java"));
    }
}

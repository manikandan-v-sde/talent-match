package com.talentmatch.resume;

import com.talentmatch.common.exception.ApiException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentTextExtractorTest {

    private final DocumentTextExtractor extractor = new DocumentTextExtractor();

    @Test
    void extractsPdfAndDocxAndRejectsInvalidFiles(@TempDir Path dir) throws Exception {
        Path pdf = dir.resolve("resume.pdf");
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                stream.setFont(PDType1Font.HELVETICA, 12);
                stream.newLineAtOffset(50, 700);
                stream.showText("Alex Rivera");
                stream.endText();
            }
            document.save(pdf.toFile());
        }
        assertTrue(extractor.extract(pdf, extractor.detectMime(pdf, "resume.pdf"), 20, 100).contains("Alex Rivera"));

        Path docx = dir.resolve("resume.docx");
        try (XWPFDocument document = new XWPFDocument()) {
            XWPFParagraph paragraph = document.createParagraph();
            XWPFRun run = paragraph.createRun();
            run.setText("Alex Rivera");
            document.write(Files.newOutputStream(docx));
        }
        assertTrue(extractor.extract(docx, extractor.detectMime(docx, "resume.docx"), 20, 100).contains("Alex Rivera"));

        Path fake = dir.resolve("notes.pdf");
        Files.writeString(fake, "this is not a pdf");
        assertThrows(ApiException.class, () -> extractor.detectMime(fake, "notes.pdf"));
    }
}

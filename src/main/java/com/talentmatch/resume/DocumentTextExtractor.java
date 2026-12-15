package com.talentmatch.resume;

import com.talentmatch.common.exception.ApiException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.tika.Tika;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

@Component
public class DocumentTextExtractor {

    static final String PDF = "application/pdf";
    static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final Set<String> ALLOWED = Set.of(PDF, DOCX);
    private final Tika tika = new Tika();

    public String detectMime(Path path, String originalName) {
        try (InputStream input = Files.newInputStream(path)) {
            String detected = tika.detect(input, originalName);
            if (detected == null || !ALLOWED.contains(detected)) {
                throw ApiException.badRequest("Only PDF and DOCX resumes are accepted");
            }
            if (!magicMatches(path, detected)) {
                throw ApiException.badRequest("File contents do not match the declared document type");
            }
            return detected;
        } catch (IOException ex) {
            throw ApiException.badRequest("The uploaded file could not be read");
        }
    }

    public String extract(Path path, String mime, int maxPdfPages, int maxParagraphs) {
        try {
            if (PDF.equals(mime)) {
                return extractPdf(path, maxPdfPages);
            }
            if (DOCX.equals(mime)) {
                return extractDocx(path, maxParagraphs);
            }
            throw ApiException.badRequest("Only PDF and DOCX resumes are accepted");
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw ApiException.badRequest("The resume could not be read. Upload a valid PDF or DOCX file.");
        }
    }

    private static boolean magicMatches(Path path, String mime) throws IOException {
        byte[] header = new byte[5];
        try (InputStream input = Files.newInputStream(path)) {
            int read = input.read(header);
            if (read < 4) {
                return false;
            }
        }
        if (PDF.equals(mime)) {
            return header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F';
        }
        return header[0] == 'P' && header[1] == 'K';
    }

    private static String extractPdf(Path path, int maxPages) throws IOException {
        try (PDDocument document = PDDocument.load(path.toFile())) {
            if (document.isEncrypted()) {
                throw ApiException.badRequest("Encrypted PDFs are not accepted");
            }
            if (document.getNumberOfPages() > maxPages) {
                throw ApiException.badRequest("PDF resumes are limited to " + maxPages + " pages");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        }
    }

    private static String extractDocx(Path path, int maxParagraphs) throws IOException {
        ZipSecureFile.setMinInflateRatio(0.01d);
        ZipSecureFile.setMaxEntrySize(10L * 1024 * 1024);
        try (InputStream input = Files.newInputStream(path); XWPFDocument document = new XWPFDocument(input)) {
            StringBuilder text = new StringBuilder();
            int count = 0;
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                count++;
                if (count > maxParagraphs) {
                    throw ApiException.badRequest("DOCX resumes exceed the paragraph limit");
                }
                text.append(paragraph.getText()).append('\n');
            }
            return text.toString();
        }
    }

    public static String extensionFor(String mime) {
        if (PDF.equals(mime)) {
            return ".pdf";
        }
        if (DOCX.equals(mime)) {
            return ".docx";
        }
        return "";
    }

    public static boolean allowedName(String filename) {
        if (filename == null) {
            return false;
        }
        String lower = filename.toLowerCase(Locale.ROOT);
        return lower.endsWith(".pdf") || lower.endsWith(".docx");
    }
}

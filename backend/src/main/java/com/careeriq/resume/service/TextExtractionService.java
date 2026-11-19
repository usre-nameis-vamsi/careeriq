package com.careeriq.resume.service;

import com.careeriq.resume.entity.ExtractionStatus;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
public class TextExtractionService {

    private static final Logger log = LoggerFactory.getLogger(TextExtractionService.class);

    public record ExtractionResult(
            ExtractionStatus status,
            String text,
            String message
    ) {
        public static ExtractionResult success(String text) {
            return new ExtractionResult(ExtractionStatus.COMPLETED, text, null);
        }

        public static ExtractionResult failed(String message) {
            return new ExtractionResult(ExtractionStatus.FAILED, null, message);
        }
    }

    public ExtractionResult extractText(Path filePath, String extension) {
        if (filePath == null || !Files.exists(filePath)) {
            return ExtractionResult.failed("Target document was not found on server.");
        }

        String normalizedExt = extension != null ? extension.toLowerCase().trim() : "";
        try {
            return switch (normalizedExt) {
                case "pdf" -> extractFromPdf(filePath.toFile());
                case "docx" -> extractFromDocx(filePath);
                default -> ExtractionResult.failed("Unsupported file extension: ." + normalizedExt);
            };
        } catch (Exception e) {
            log.error("Failed to extract text from document {}: {}", filePath.getFileName(), e.getMessage());
            return ExtractionResult.failed("Document text extraction failed: " + e.getMessage());
        }
    }

    public ExtractionResult extractText(InputStream inputStream, String extension) {
        if (inputStream == null) {
            return ExtractionResult.failed("Target document stream was null.");
        }
        String normalizedExt = extension != null ? extension.toLowerCase().trim() : "";
        try {
            return switch (normalizedExt) {
                case "pdf" -> extractFromPdfBytes(inputStream.readAllBytes());
                case "docx" -> extractFromDocxStream(inputStream);
                default -> ExtractionResult.failed("Unsupported file extension: ." + normalizedExt);
            };
        } catch (Exception e) {
            log.error("Failed to extract text from stream with extension {}: {}", normalizedExt, e.getMessage());
            return ExtractionResult.failed("Document text extraction failed: " + e.getMessage());
        }
    }

    public ExtractionResult extractText(byte[] bytes, String extension) {
        if (bytes == null || bytes.length == 0) {
            return ExtractionResult.failed("Document byte array was null or empty.");
        }
        String normalizedExt = extension != null ? extension.toLowerCase().trim() : "";
        try {
            return switch (normalizedExt) {
                case "pdf" -> extractFromPdfBytes(bytes);
                case "docx" -> extractFromDocxStream(new ByteArrayInputStream(bytes));
                default -> ExtractionResult.failed("Unsupported file extension: ." + normalizedExt);
            };
        } catch (Exception e) {
            log.error("Failed to extract text from bytes with extension {}: {}", normalizedExt, e.getMessage());
            return ExtractionResult.failed("Document text extraction failed: " + e.getMessage());
        }
    }

    private ExtractionResult extractFromPdf(File pdfFile) {
        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            return processPdfDocument(document, pdfFile.getName());
        } catch (Exception e) {
            log.warn("PDF extraction exception on file {}: {}", pdfFile.getName(), e.getMessage());
            return ExtractionResult.failed("Unable to parse PDF content: " + e.getMessage());
        }
    }

    private ExtractionResult extractFromPdfBytes(byte[] pdfBytes) {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            return processPdfDocument(document, "byte-stream");
        } catch (Exception e) {
            log.warn("PDF extraction exception from byte stream: {}", e.getMessage());
            return ExtractionResult.failed("Unable to parse PDF content: " + e.getMessage());
        }
    }

    private ExtractionResult processPdfDocument(PDDocument document, String sourceLabel) {
        if (document.isEncrypted()) {
            return ExtractionResult.failed("Document is password protected or encrypted. Please remove password protection.");
        }

        try {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String rawText = stripper.getText(document);

            if (rawText == null || rawText.trim().isEmpty()) {
                return ExtractionResult.failed("No readable text detected. The document appears to be a scanned image or empty. OCR processing may be required for scanned documents.");
            }

            String cleanText = cleanExtractedText(rawText);
            return ExtractionResult.success(cleanText);
        } catch (Exception e) {
            log.warn("PDF text stripping exception on {}: {}", sourceLabel, e.getMessage());
            return ExtractionResult.failed("Unable to parse PDF content: " + e.getMessage());
        }
    }

    private ExtractionResult extractFromDocx(Path docxPath) {
        try (InputStream is = Files.newInputStream(docxPath)) {
            return extractFromDocxStream(is);
        } catch (Exception e) {
            log.warn("DOCX extraction exception on file {}: {}", docxPath.getFileName(), e.getMessage());
            return ExtractionResult.failed("Unable to parse DOCX document: " + e.getMessage());
        }
    }

    private ExtractionResult extractFromDocxStream(InputStream is) {
        try (XWPFDocument document = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {

            String rawText = extractor.getText();
            if (rawText == null || rawText.trim().isEmpty()) {
                return ExtractionResult.failed("No readable text found in Microsoft Word document. The file may be blank.");
            }

            String cleanText = cleanExtractedText(rawText);
            return ExtractionResult.success(cleanText);
        } catch (Exception e) {
            log.warn("DOCX extraction exception from stream: {}", e.getMessage());
            return ExtractionResult.failed("Unable to parse DOCX document: " + e.getMessage());
        }
    }

    private String cleanExtractedText(String text) {
        if (text == null) return "";
        // Normalize CRLF to LF, strip control characters, reduce excessive empty lines
        return text.replace("\r\n", "\n")
                   .replace("\r", "\n")
                   .replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "")
                   .replaceAll("\n{3,}", "\n\n")
                   .trim();
    }
}

package com.careeriq.resume.service;

import com.careeriq.resume.entity.ExtractionStatus;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TextExtractionServiceTest {

    private TextExtractionService extractionService;

    @BeforeEach
    void setUp() {
        extractionService = new TextExtractionService();
    }

    @Test
    @DisplayName("Should extract text from real PDF document")
    void shouldExtractTextFromPdf(@TempDir Path tempDir) throws Exception {
        Path pdfPath = tempDir.resolve("sample.pdf");
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                stream.showText("Jane Doe - Staff Software Engineer with Java expertise");
                stream.endText();
            }
            doc.save(pdfPath.toFile());
        }

        TextExtractionService.ExtractionResult result = extractionService.extractText(pdfPath, "pdf");

        assertEquals(ExtractionStatus.COMPLETED, result.status());
        assertNotNull(result.text());
        assertTrue(result.text().contains("Jane Doe"));
        assertTrue(result.text().contains("Staff Software Engineer"));
    }

    @Test
    @DisplayName("Should extract text from real DOCX document")
    void shouldExtractTextFromDocx(@TempDir Path tempDir) throws Exception {
        Path docxPath = tempDir.resolve("sample.docx");
        try (XWPFDocument doc = new XWPFDocument();
             OutputStream out = Files.newOutputStream(docxPath)) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun run = p.createRun();
            run.setText("Bob Smith - Senior Cloud Architect specializing in AWS and Kubernetes");
            doc.write(out);
        }

        TextExtractionService.ExtractionResult result = extractionService.extractText(docxPath, "docx");

        assertEquals(ExtractionStatus.COMPLETED, result.status());
        assertNotNull(result.text());
        assertTrue(result.text().contains("Bob Smith"));
        assertTrue(result.text().contains("Senior Cloud Architect"));
    }

    @Test
    @DisplayName("Should report OCR recommendation when PDF has no readable text")
    void shouldReportOcrWhenPdfIsEmpty(@TempDir Path tempDir) throws Exception {
        Path emptyPdf = tempDir.resolve("empty.pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage()); // blank page with no text
            doc.save(emptyPdf.toFile());
        }

        TextExtractionService.ExtractionResult result = extractionService.extractText(emptyPdf, "pdf");

        assertEquals(ExtractionStatus.FAILED, result.status());
        assertNotNull(result.message());
        assertTrue(result.message().contains("OCR"));
    }

    @Test
    @DisplayName("Should handle missing file gracefully")
    void shouldHandleMissingFileGracefully(@TempDir Path tempDir) {
        Path missing = tempDir.resolve("non_existent.pdf");
        TextExtractionService.ExtractionResult result = extractionService.extractText(missing, "pdf");

        assertEquals(ExtractionStatus.FAILED, result.status());
        assertTrue(result.message().contains("not found"));
    }
}

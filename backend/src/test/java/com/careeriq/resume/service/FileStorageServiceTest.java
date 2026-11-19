package com.careeriq.resume.service;

import com.careeriq.resume.exception.InvalidFileException;
import com.careeriq.resume.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    private FileStorageService storageService;

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        storageService = new FileStorageService();
        ReflectionTestUtils.setField(storageService, "uploadDirProperty", tempDir.toString());
        ReflectionTestUtils.setField(storageService, "maxFileSizeBytes", 5242880L);
        storageService.init();
    }

    @Test
    @DisplayName("Should successfully store valid PDF file and return unique storage name")
    void shouldStoreValidPdfFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "my_resume.pdf",
                "application/pdf",
                "%PDF-1.4 sample content".getBytes()
        );

        String storageName = storageService.storeFile(file);

        assertNotNull(storageName);
        assertTrue(storageName.endsWith(".pdf"));
        assertNotEquals("my_resume.pdf", storageName);

        Resource resource = storageService.loadFileAsResource(storageName);
        assertTrue(resource.exists());
        assertTrue(resource.isReadable());
    }

    @Test
    @DisplayName("Should reject unsupported file extensions")
    void shouldRejectUnsupportedFileExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "script.sh",
                "text/x-shellscript",
                "echo hello".getBytes()
        );

        InvalidFileException ex = assertThrows(InvalidFileException.class, () -> storageService.storeFile(file));
        assertTrue(ex.getMessage().contains("Unsupported file type"));
    }

    @Test
    @DisplayName("Should reject empty files")
    void shouldRejectEmptyFiles() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.pdf",
                "application/pdf",
                new byte[0]
        );

        assertThrows(InvalidFileException.class, () -> storageService.storeFile(file));
    }

    @Test
    @DisplayName("Should safely delete stored file")
    void shouldSafelyDeleteFile() {
        byte[] validDocx = new byte[]{0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x06, 0x00};
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "doc.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                validDocx
        );

        String storageName = storageService.storeFile(file);
        assertNotNull(storageService.loadFileAsResource(storageName));

        storageService.deleteFile(storageName);

        assertThrows(ResourceNotFoundException.class, () -> storageService.loadFileAsResource(storageName));
    }

    @Test
    @DisplayName("Should reject file when magic bytes do not match PDF specification")
    void shouldRejectMismatchedPdfMagicBytes() {
        MockMultipartFile fakePdf = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf", "NOT_A_REAL_PDF_STREAM".getBytes()
        );
        InvalidFileException ex = assertThrows(InvalidFileException.class, () -> storageService.storeFile(fakePdf));
        assertTrue(ex.getMessage().contains("invalid header magic bytes"), ex.getMessage());
    }

    @Test
    @DisplayName("Should reject local storage fallback in production profile when R2 is not active")
    void shouldRejectLocalFallbackInProductionProfile() {
        org.springframework.mock.env.MockEnvironment prodEnv = new org.springframework.mock.env.MockEnvironment();
        prodEnv.setActiveProfiles("prod");

        FileStorageService prodStorageService = new FileStorageService(null, null, prodEnv);
        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.5 valid resume".getBytes()
        );

        com.careeriq.resume.exception.FileStorageException ex = assertThrows(
                com.careeriq.resume.exception.FileStorageException.class,
                () -> prodStorageService.storeFile(validPdf, 1L)
        );
        assertTrue(ex.getMessage().contains("Production environment strictly requires configured Cloudflare R2"), ex.getMessage());
    }

    @Test
    @DisplayName("Should handle missing file deletion without throwing")
    void shouldHandleMissingFileDeletionGracefully() {
        assertDoesNotThrow(() -> storageService.deleteFile("non_existent_file.pdf"));
    }
}

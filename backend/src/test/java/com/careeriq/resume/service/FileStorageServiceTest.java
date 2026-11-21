package com.careeriq.resume.service;

import com.careeriq.resume.exception.InvalidFileException;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.storage.R2Properties;
import com.careeriq.resume.storage.R2StorageService;
import com.careeriq.resume.storage.b2.B2Properties;
import com.careeriq.resume.storage.b2.B2StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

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
    @DisplayName("Should reject local storage fallback in production profile when neither B2 nor R2 is active")
    void shouldRejectLocalFallbackInProductionProfile() {
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");

        FileStorageService prodStorageService = new FileStorageService(null, null, null, null, prodEnv);
        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.5 valid resume".getBytes()
        );

        com.careeriq.resume.exception.FileStorageException ex = assertThrows(
                com.careeriq.resume.exception.FileStorageException.class,
                () -> prodStorageService.storeFile(validPdf, 1L)
        );
        assertTrue(ex.getMessage().contains("Production environment strictly requires configured cloud object storage"), ex.getMessage());
    }

    @Test
    @DisplayName("Should prefer Backblaze B2 when both B2 and R2 are active")
    void shouldPreferB2WhenBothB2AndR2AreActive() {
        B2StorageService mockB2 = mock(B2StorageService.class);
        B2Properties mockB2Props = mock(B2Properties.class);
        R2StorageService mockR2 = mock(R2StorageService.class);
        R2Properties mockR2Props = mock(R2Properties.class);

        when(mockB2Props.isConfigured()).thenReturn(true);
        when(mockB2.isConfigured()).thenReturn(true);
        when(mockB2.storeFile(any(), anyLong())).thenReturn("resumes/users/42/b2-file.pdf");

        FileStorageService service = new FileStorageService(mockB2, mockB2Props, mockR2, mockR2Props, null);
        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.5 valid resume".getBytes()
        );

        String resultKey = service.storeFile(validPdf, 42L);

        assertEquals("resumes/users/42/b2-file.pdf", resultKey);
        verify(mockB2).storeFile(validPdf, 42L);
        verify(mockR2, never()).storeFile(any(), anyLong());
    }

    @Test
    @DisplayName("Should fall back to Cloudflare R2 when B2 is inactive")
    void shouldFallBackToR2WhenB2IsInactive() {
        B2StorageService mockB2 = mock(B2StorageService.class);
        B2Properties mockB2Props = mock(B2Properties.class);
        R2StorageService mockR2 = mock(R2StorageService.class);
        R2Properties mockR2Props = mock(R2Properties.class);

        when(mockB2Props.isConfigured()).thenReturn(false);
        when(mockR2Props.isConfigured()).thenReturn(true);
        when(mockR2.isConfigured()).thenReturn(true);
        when(mockR2.storeFile(any(), anyLong())).thenReturn("resumes/users/42/r2-file.pdf");

        FileStorageService service = new FileStorageService(mockB2, mockB2Props, mockR2, mockR2Props, null);
        MockMultipartFile validPdf = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.5 valid resume".getBytes()
        );

        String resultKey = service.storeFile(validPdf, 42L);

        assertEquals("resumes/users/42/r2-file.pdf", resultKey);
        verify(mockB2, never()).storeFile(any(), anyLong());
        verify(mockR2).storeFile(validPdf, 42L);
    }

    @Test
    @DisplayName("Should seamlessly load existing Cloudflare R2 resume when B2 does not have it (Backward Compatibility)")
    void shouldLoadExistingR2ResumeWhenB2DoesNotHaveIt() {
        B2StorageService mockB2 = mock(B2StorageService.class);
        B2Properties mockB2Props = mock(B2Properties.class);
        R2StorageService mockR2 = mock(R2StorageService.class);
        R2Properties mockR2Props = mock(R2Properties.class);

        when(mockB2Props.isConfigured()).thenReturn(true);
        when(mockB2.isConfigured()).thenReturn(true);
        when(mockR2Props.isConfigured()).thenReturn(true);
        when(mockR2.isConfigured()).thenReturn(true);

        String existingR2Key = "resumes/users/42/legacy-r2.pdf";
        // B2 does not have the existing key
        when(mockB2.exists(existingR2Key)).thenReturn(false);
        // R2 has it
        when(mockR2.exists(existingR2Key)).thenReturn(true);
        Resource r2Resource = new ByteArrayResource("legacy pdf content".getBytes());
        when(mockR2.loadFileAsResource(existingR2Key)).thenReturn(r2Resource);

        FileStorageService service = new FileStorageService(mockB2, mockB2Props, mockR2, mockR2Props, null);

        Resource loaded = service.loadFileAsResource(existingR2Key);
        assertNotNull(loaded);
        assertSame(r2Resource, loaded);
        verify(mockB2, never()).loadFileAsResource(any());
        verify(mockR2).loadFileAsResource(existingR2Key);
    }

    @Test
    @DisplayName("Should handle missing file deletion without throwing")
    void shouldHandleMissingFileDeletionGracefully() {
        assertDoesNotThrow(() -> storageService.deleteFile("non_existent_file.pdf"));
    }
}

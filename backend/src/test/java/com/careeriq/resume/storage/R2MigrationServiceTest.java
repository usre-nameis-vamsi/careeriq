package com.careeriq.resume.storage;

import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.resume.service.FileStorageService;
import com.careeriq.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Phase 5.2.1: Cloudflare R2 Migration & Verification Tests")
class R2MigrationServiceTest {

    @Mock
    private ResumeRepository resumeRepository;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private R2StorageService r2StorageService;

    @TempDir
    Path tempDir;

    private R2Properties r2Properties;
    private R2MigrationService migrationService;
    private User testUser;

    @BeforeEach
    void setUp() {
        r2Properties = new R2Properties();
        r2Properties.setEnabled(true);
        r2Properties.setAccountId("test-account");
        r2Properties.setAccessKeyId("test-key");
        r2Properties.setSecretAccessKey("test-secret");
        r2Properties.setBucketName("test-bucket");
        r2Properties.setEndpoint("https://test-account.r2.cloudflarestorage.com");

        migrationService = new R2MigrationService(resumeRepository, fileStorageService, r2StorageService, r2Properties);

        testUser = new User("user@test.com", "Test User", "+1234567890", "passHash", "USER");
        testUser.setId(10L);
    }

    @Test
    @DisplayName("Dry-run migration should simulate migration without mutating database or cloud storage")
    void testDryRunMigration() throws IOException {
        Path localFile = tempDir.resolve("local-resume-1.pdf");
        Files.writeString(localFile, "%PDF-1.4 test content");

        Resume resume = new Resume("Software Engineer", "Alice", "alice@test.com", null, "Dev", "Summary", "Java", 3, "B.S.");
        resume.setId(1L);
        resume.setUser(testUser);
        resume.setFileStorageName("local-resume-1.pdf");
        resume.setFileOriginalName("Alice_Resume.pdf");
        resume.setFileSizeBytes(Files.size(localFile));

        when(resumeRepository.findAllWithFile()).thenReturn(List.of(resume));
        when(fileStorageService.isR2Key("local-resume-1.pdf")).thenReturn(false);
        when(fileStorageService.getFilePath("local-resume-1.pdf")).thenReturn(localFile);

        R2MigrationService.MigrationReport report = migrationService.migrateLocalFilesToR2(true);

        assertNotNull(report);
        assertTrue(report.dryRun());
        assertEquals(1, report.totalChecked());
        assertEquals(1, report.migratedSuccessfully());
        assertEquals(0, report.alreadyInR2());
        assertEquals(0, report.missingLocalFiles());
        assertEquals(0, report.failed());

        // Verify no write operations were performed
        verify(r2StorageService, never()).storeBytes(any(), any(), any(), any());
        verify(resumeRepository, never()).save(any(Resume.class));
    }

    @Test
    @DisplayName("Live migration should upload to R2, verify object, update database, and preserve local file")
    void testLiveMigrationSuccess() throws IOException {
        Path localFile = tempDir.resolve("local-resume-2.pdf");
        byte[] content = "%PDF-1.5 full binary resume content".getBytes();
        Files.write(localFile, content);

        Resume resume = new Resume("Senior Architect", "Bob", "bob@test.com", null, "Architect", "Summary", "Cloud", 8, "M.S.");
        resume.setId(2L);
        resume.setUser(testUser);
        resume.setFileStorageName("local-resume-2.pdf");
        resume.setFileOriginalName("Bob_CV.pdf");
        resume.setFileContentType("application/pdf");
        resume.setFileSizeBytes((long) content.length);

        when(r2StorageService.isConfigured()).thenReturn(true);
        when(resumeRepository.findAllWithFile()).thenReturn(List.of(resume));
        when(fileStorageService.isR2Key("local-resume-2.pdf")).thenReturn(false);
        when(fileStorageService.getFilePath("local-resume-2.pdf")).thenReturn(localFile);

        String generatedR2Key = "resumes/users/10/r2-uuid-bob.pdf";
        when(r2StorageService.storeBytes(eq(content), eq("Bob_CV.pdf"), eq("application/pdf"), eq(10L)))
                .thenReturn(generatedR2Key);
        when(r2StorageService.exists(generatedR2Key)).thenReturn(true);
        when(r2StorageService.getFileSize(generatedR2Key)).thenReturn((long) content.length);

        R2MigrationService.MigrationReport report = migrationService.migrateLocalFilesToR2(false);

        assertNotNull(report);
        assertFalse(report.dryRun());
        assertEquals(1, report.totalChecked());
        assertEquals(1, report.migratedSuccessfully());
        assertEquals(0, report.failed());

        // Verify database was updated with the verified R2 key
        assertEquals(generatedR2Key, resume.getFileStorageName());
        verify(resumeRepository, times(1)).save(resume);

        // Verify local file is strictly PRESERVED as backup (not deleted)
        assertTrue(Files.exists(localFile), "Local resume file must not be deleted during migration!");
    }

    @Test
    @DisplayName("Migration should skip resumes already stored in R2")
    void testSkipAlreadyMigrated() {
        Resume resume = new Resume("Lead Dev", "Charlie", "charlie@test.com", null, "Lead", "Summary", "Spring", 5, "B.S.");
        resume.setId(3L);
        resume.setUser(testUser);
        resume.setFileStorageName("resumes/users/10/existing-r2.pdf");

        when(resumeRepository.findAllWithFile()).thenReturn(List.of(resume));
        when(fileStorageService.isR2Key("resumes/users/10/existing-r2.pdf")).thenReturn(true);

        R2MigrationService.MigrationReport report = migrationService.migrateLocalFilesToR2(true);

        assertEquals(1, report.totalChecked());
        assertEquals(1, report.alreadyInR2());
        assertEquals(0, report.migratedSuccessfully());
        verify(fileStorageService, never()).getFilePath(anyString());
    }

    @Test
    @DisplayName("Migration should handle missing local file gracefully without throwing exception")
    void testHandleMissingLocalFile() {
        Resume resume = new Resume("Dev", "Dave", "dave@test.com", null, "Dev", "Summary", "Java", 2, "B.S.");
        resume.setId(4L);
        resume.setUser(testUser);
        resume.setFileStorageName("missing-file.pdf");

        Path nonExistent = tempDir.resolve("missing-file.pdf"); // Not created

        when(resumeRepository.findAllWithFile()).thenReturn(List.of(resume));
        when(fileStorageService.isR2Key("missing-file.pdf")).thenReturn(false);
        when(fileStorageService.getFilePath("missing-file.pdf")).thenReturn(nonExistent);

        R2MigrationService.MigrationReport report = migrationService.migrateLocalFilesToR2(true);

        assertEquals(1, report.totalChecked());
        assertEquals(1, report.missingLocalFiles());
        assertEquals(0, report.migratedSuccessfully());
    }

    @Test
    @DisplayName("Integrity verification should confirm intact R2 objects and flag missing keys")
    void testVerifyR2Integrity() {
        Resume intact = new Resume("Role 1", "User 1", "u1@test.com", null, "Dev", "S", "J", 1, "B");
        intact.setId(11L);
        intact.setFileStorageName("resumes/users/10/intact.pdf");
        intact.setFileSizeBytes(2048L);

        Resume missing = new Resume("Role 2", "User 2", "u2@test.com", null, "Dev", "S", "J", 1, "B");
        missing.setId(12L);
        missing.setFileStorageName("resumes/users/10/missing.pdf");
        missing.setFileSizeBytes(4096L);

        when(r2StorageService.isConfigured()).thenReturn(true);
        when(resumeRepository.findAllWithFile()).thenReturn(List.of(intact, missing));
        when(fileStorageService.isR2Key("resumes/users/10/intact.pdf")).thenReturn(true);
        when(fileStorageService.isR2Key("resumes/users/10/missing.pdf")).thenReturn(true);

        when(r2StorageService.exists("resumes/users/10/intact.pdf")).thenReturn(true);
        when(r2StorageService.getFileSize("resumes/users/10/intact.pdf")).thenReturn(2048L);

        when(r2StorageService.exists("resumes/users/10/missing.pdf")).thenReturn(false);

        R2MigrationService.VerificationReport report = migrationService.verifyR2StorageIntegrity();

        assertNotNull(report);
        assertEquals(2, report.totalChecked());
        assertEquals(1, report.verifiedIntact());
        assertEquals(1, report.missingInR2());
        assertEquals(0, report.sizeMismatched());
    }
}

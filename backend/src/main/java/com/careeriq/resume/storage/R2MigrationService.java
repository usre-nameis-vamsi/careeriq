package com.careeriq.resume.storage;

import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.resume.service.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class R2MigrationService {

    private static final Logger log = LoggerFactory.getLogger(R2MigrationService.class);

    private final ResumeRepository resumeRepository;
    private final FileStorageService fileStorageService;
    private final R2StorageService r2StorageService;
    private final R2Properties r2Properties;

    public record MigrationReport(
            int totalChecked,
            int alreadyInR2,
            int migratedSuccessfully,
            int missingLocalFiles,
            int failed,
            boolean dryRun,
            List<String> details
    ) {}

    public record VerificationReport(
            int totalChecked,
            int verifiedIntact,
            int missingInR2,
            int sizeMismatched,
            List<String> issues
    ) {}

    @Autowired
    public R2MigrationService(ResumeRepository resumeRepository,
                              FileStorageService fileStorageService,
                              ObjectProvider<R2StorageService> r2StorageServiceProvider,
                              R2Properties r2Properties) {
        this.resumeRepository = resumeRepository;
        this.fileStorageService = fileStorageService;
        this.r2StorageService = r2StorageServiceProvider != null ? r2StorageServiceProvider.getIfAvailable() : null;
        this.r2Properties = r2Properties;
    }

    public R2MigrationService(ResumeRepository resumeRepository,
                              FileStorageService fileStorageService,
                              R2StorageService r2StorageService,
                              R2Properties r2Properties) {
        this.resumeRepository = resumeRepository;
        this.fileStorageService = fileStorageService;
        this.r2StorageService = r2StorageService;
        this.r2Properties = r2Properties;
    }

    public boolean isR2Ready() {
        return r2Properties != null && r2Properties.isConfigured()
                && r2StorageService != null && r2StorageService.isConfigured();
    }

    @Transactional
    public MigrationReport migrateLocalFilesToR2(boolean dryRun) {
        if (!dryRun && !isR2Ready()) {
            throw new IllegalStateException("Cloudflare R2 is not configured or ready. Cannot execute live migration.");
        }

        List<Resume> resumes = resumeRepository.findAllWithFile();
        int totalChecked = resumes.size();
        int alreadyInR2 = 0;
        int migrated = 0;
        int missingLocal = 0;
        int failed = 0;
        List<String> details = new ArrayList<>();

        log.info("Starting resume storage migration. Total records with file references: {}. DryRun: {}",
                totalChecked, dryRun);

        for (Resume resume : resumes) {
            String storageName = resume.getFileStorageName();
            Long userId = resume.getUser() != null ? resume.getUser().getId() : null;

            if (fileStorageService.isR2Key(storageName)) {
                alreadyInR2++;
                details.add("Resume ID " + resume.getId() + " is already stored in Cloudflare R2: " + storageName);
                continue;
            }

            // Local file check
            Path localPath = fileStorageService.getFilePath(storageName);
            if (localPath == null || !Files.exists(localPath)) {
                missingLocal++;
                String msg = "Resume ID " + resume.getId() + " local file not found on disk: " + storageName;
                log.warn(msg);
                details.add(msg);
                continue;
            }

            try {
                long localFileSize = Files.size(localPath);
                String originalFilename = resume.getFileOriginalName() != null
                        ? resume.getFileOriginalName()
                        : storageName;
                String contentType = resume.getFileContentType() != null
                        ? resume.getFileContentType()
                        : "application/octet-stream";

                if (dryRun) {
                    migrated++;
                    details.add("[DRY-RUN] Would migrate Resume ID " + resume.getId() +
                            " (" + originalFilename + ", " + localFileSize + " bytes) to Cloudflare R2");
                    continue;
                }

                // Live migration
                byte[] bytes = Files.readAllBytes(localPath);
                String sha256 = calculateSha256(bytes);
                String targetR2Key = r2StorageService.storeBytes(bytes, originalFilename, contentType, userId);

                // Verification check: ensure object exists in R2 and length matches
                boolean exists = r2StorageService.exists(targetR2Key);
                long r2Size = r2StorageService.getFileSize(targetR2Key);

                if (!exists || r2Size != localFileSize) {
                    failed++;
                    String err = "Verification failed after uploading Resume ID " + resume.getId() +
                            " to R2 (local size: " + localFileSize + ", R2 size: " + r2Size + "). Aborting record update.";
                    log.error(err);
                    details.add(err);
                    continue;
                }

                // Update database reference
                resume.setFileStorageName(targetR2Key);
                resumeRepository.save(resume);

                migrated++;
                String successMsg = "Migrated Resume ID " + resume.getId() +
                        " to R2 key '" + targetR2Key + "' (SHA-256: " + sha256 + ", size: " + localFileSize +
                        " bytes) and verified integrity (local file preserved as backup).";
                log.info(successMsg);
                details.add(successMsg);

            } catch (Exception e) {
                failed++;
                String err = "Exception during migration of Resume ID " + resume.getId() + ": " + e.getMessage();
                log.error(err, e);
                details.add(err);
            }
        }

        log.info("Storage migration finished. Total: {}, Migrated: {}, Already in R2: {}, Missing Local: {}, Failed: {}",
                totalChecked, migrated, alreadyInR2, missingLocal, failed);

        return new MigrationReport(totalChecked, alreadyInR2, migrated, missingLocal, failed, dryRun, details);
    }

    @Transactional(readOnly = true)
    public VerificationReport verifyR2StorageIntegrity() {
        if (!isR2Ready()) {
            throw new IllegalStateException("Cloudflare R2 is not configured or ready. Cannot verify R2 integrity.");
        }

        List<Resume> resumes = resumeRepository.findAllWithFile();
        int totalChecked = 0;
        int verifiedIntact = 0;
        int missingInR2 = 0;
        int sizeMismatched = 0;
        List<String> issues = new ArrayList<>();

        for (Resume resume : resumes) {
            String storageName = resume.getFileStorageName();
            if (!fileStorageService.isR2Key(storageName)) {
                continue; // Skip local files
            }

            totalChecked++;
            try {
                if (!r2StorageService.exists(storageName)) {
                    missingInR2++;
                    issues.add("Resume ID " + resume.getId() + " key '" + storageName + "' not found in R2.");
                    continue;
                }

                long r2Size = r2StorageService.getFileSize(storageName);
                Long dbSize = resume.getFileSizeBytes();
                if (dbSize != null && dbSize > 0 && r2Size != dbSize) {
                    sizeMismatched++;
                    issues.add("Resume ID " + resume.getId() + " size mismatch (DB: " + dbSize + ", R2: " + r2Size + ").");
                    continue;
                }

                verifiedIntact++;
            } catch (Exception e) {
                missingInR2++;
                issues.add("Resume ID " + resume.getId() + " verification error: " + e.getMessage());
            }
        }

        return new VerificationReport(totalChecked, verifiedIntact, missingInR2, sizeMismatched, issues);
    }

    private String calculateSha256(byte[] data) {
        if (data == null) return "empty";
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "unknown";
        }
    }
}

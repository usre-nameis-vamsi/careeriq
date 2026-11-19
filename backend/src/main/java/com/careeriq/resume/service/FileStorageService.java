package com.careeriq.resume.service;

import com.careeriq.resume.exception.FileStorageException;
import com.careeriq.resume.exception.InvalidFileException;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.storage.R2Properties;
import com.careeriq.resume.storage.R2StorageService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/x-tika-ooxml",
            "application/octet-stream" // fallback from some browser clients for docx
    );

    @Value("${app.upload.dir:uploads/resumes}")
    private String uploadDirProperty = "uploads/resumes";

    @Value("${app.upload.max-file-size-bytes:5242880}")
    private long maxFileSizeBytes = 5242880;

    private Path rootStorageLocation;

    @Autowired(required = false)
    private R2StorageService r2StorageService;

    @Autowired(required = false)
    private R2Properties r2Properties;

    @Autowired(required = false)
    private Environment environment;

    public FileStorageService() {
    }

    public FileStorageService(R2StorageService r2StorageService, R2Properties r2Properties) {
        this(r2StorageService, r2Properties, null);
    }

    public FileStorageService(R2StorageService r2StorageService, R2Properties r2Properties, Environment environment) {
        this.r2StorageService = r2StorageService;
        this.r2Properties = r2Properties;
        this.environment = environment;
    }

    public boolean isProduction() {
        if (environment == null) return false;
        return environment.matchesProfiles("prod") || environment.matchesProfiles("production");
    }

    @PostConstruct
    public void init() {
        this.rootStorageLocation = Paths.get(uploadDirProperty).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootStorageLocation);
            log.info("Resume file storage directory initialized at: {}", this.rootStorageLocation);
        } catch (IOException e) {
            throw new FileStorageException("Could not create storage directory: " + this.rootStorageLocation, e);
        }
    }

    public boolean isR2Active() {
        return r2Properties != null && r2Properties.isConfigured()
                && r2StorageService != null && r2StorageService.isConfigured();
    }

    public boolean isR2Key(String storageFileName) {
        if (storageFileName == null) return false;
        return storageFileName.startsWith(R2StorageService.KEY_PREFIX) || storageFileName.contains("/");
    }

    public void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Uploaded file cannot be null or empty.");
        }

        if (file.getSize() > maxFileSizeBytes) {
            throw new InvalidFileException("File size (" + (file.getSize() / 1024) + " KB) exceeds maximum allowed limit of " +
                    (maxFileSizeBytes / (1024 * 1024)) + " MB.");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new InvalidFileException("Original filename cannot be empty.");
        }

        String extension = getFileExtension(originalFilename);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new InvalidFileException("Unsupported file type '." + extension +
                    "'. Only PDF (.pdf) and Microsoft Word (.docx) documents are supported.");
        }

        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()) {
            String normalizedMime = contentType.toLowerCase(Locale.ROOT);
            if (!ALLOWED_MIME_TYPES.contains(normalizedMime)) {
                log.warn("MIME type '{}' not strictly in standard list, but extension is .{}", normalizedMime, extension);
            }
        }

        // Verify header magic bytes
        try (InputStream is = file.getInputStream()) {
            byte[] header = is.readNBytes(4);
            validateFileMagicBytes(header, extension);
        } catch (InvalidFileException e) {
            throw e;
        } catch (IOException e) {
            log.warn("Could not inspect header bytes for file: {}", e.getMessage());
        }
    }

    public static void validateFileMagicBytes(byte[] header, String extension) {
        if (header == null || header.length < 4) {
            throw new InvalidFileException("File is corrupted or too small to be a valid document.");
        }
        if ("pdf".equalsIgnoreCase(extension)) {
            // PDF must start with %PDF (0x25, 0x50, 0x44, 0x46)
            if (header[0] != 0x25 || header[1] != 0x50 || header[2] != 0x44 || header[3] != 0x46) {
                throw new InvalidFileException("File content does not match standard PDF file format (invalid header magic bytes).");
            }
        } else if ("docx".equalsIgnoreCase(extension)) {
            // DOCX is a ZIP container, must start with PK\x03\x04 (0x50, 0x4B, 0x03, 0x04)
            if (header[0] != 0x50 || header[1] != 0x4B || header[2] != 0x03 || header[3] != 0x04) {
                throw new InvalidFileException("File content does not match standard Microsoft Word (.docx) format (invalid header magic bytes).");
            }
        }
    }

    public String storeFile(MultipartFile file, Long userId) {
        validateFile(file);

        if (isR2Active()) {
            log.info("Storing resume in Cloudflare R2 for user ID: {}", userId);
            return r2StorageService.storeFile(file, userId);
        }

        if (isProduction()) {
            throw new FileStorageException(
                    "Production environment strictly requires configured Cloudflare R2 persistent storage. " +
                    "Local filesystem storage fallback is disabled in production to prevent data loss on ephemeral containers."
            );
        }

        return storeFileLocally(file);
    }

    public String storeFile(MultipartFile file) {
        return storeFile(file, null);
    }

    private String storeFileLocally(MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        String extension = getFileExtension(originalFilename);
        String uniqueStorageName = UUID.randomUUID().toString() + "." + extension;

        try {
            Path targetLocation = this.rootStorageLocation.resolve(uniqueStorageName).normalize();

            // Strict security: prevent path traversal
            if (!targetLocation.startsWith(this.rootStorageLocation)) {
                throw new InvalidFileException("Cannot store file outside current storage directory.");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetLocation, StandardCopyOption.REPLACE_EXISTING);
            }

            log.info("Stored uploaded resume file '{}' as local identifier '{}'", originalFilename, uniqueStorageName);
            return uniqueStorageName;
        } catch (IOException e) {
            throw new FileStorageException("Failed to store file locally: " + originalFilename, e);
        }
    }

    public Resource loadFileAsResource(String storageFileName) {
        if (storageFileName == null || storageFileName.isBlank()) {
            throw new ResourceNotFoundException("No file associated with this resume.");
        }

        if (isR2Key(storageFileName)) {
            if (r2StorageService != null && r2StorageService.isConfigured()) {
                return r2StorageService.loadFileAsResource(storageFileName);
            } else {
                throw new FileStorageException("Resume is stored in Cloudflare R2, but R2 service is not currently configured.");
            }
        }

        // Local filesystem loading for existing/legacy resumes:
        try {
            Path filePath = this.rootStorageLocation.resolve(storageFileName).normalize();
            if (!filePath.startsWith(this.rootStorageLocation)) {
                throw new InvalidFileException("Access to path outside storage directory is forbidden.");
            }

            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new ResourceNotFoundException("Resume file not found on server storage: " + storageFileName);
            }
        } catch (MalformedURLException e) {
            throw new ResourceNotFoundException("Resume file URL is malformed: " + storageFileName);
        }
    }

    public Path getFilePath(String storageFileName) {
        if (storageFileName == null || storageFileName.isBlank() || isR2Key(storageFileName)) {
            return null;
        }
        Path filePath = this.rootStorageLocation.resolve(storageFileName).normalize();
        if (!filePath.startsWith(this.rootStorageLocation)) {
            throw new InvalidFileException("Access outside storage directory is forbidden.");
        }
        return filePath;
    }

    public void deleteFile(String storageFileName) {
        if (storageFileName == null || storageFileName.isBlank()) {
            return;
        }

        if (isR2Key(storageFileName)) {
            if (r2StorageService != null && r2StorageService.isConfigured()) {
                r2StorageService.deleteFile(storageFileName);
            } else {
                log.warn("Cannot delete R2 object '{}' because Cloudflare R2 service is not configured.", storageFileName);
            }
            return;
        }

        // Local deletion
        try {
            Path filePath = this.rootStorageLocation.resolve(storageFileName).normalize();
            if (!filePath.startsWith(this.rootStorageLocation)) {
                log.warn("Security check prevented deleting file outside storage directory: {}", storageFileName);
                return;
            }
            boolean deleted = Files.deleteIfExists(filePath);
            if (deleted) {
                log.info("Deleted physical resume file: {}", storageFileName);
            } else {
                log.warn("File was already absent from storage: {}", storageFileName);
            }
        } catch (IOException e) {
            log.error("Failed to delete file '{}' from storage: {}", storageFileName, e.getMessage());
            // Do not rethrow so database deletion can proceed cleanly
        }
    }

    public String getFileExtension(String filename) {
        if (filename == null) return "";
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(dotIndex + 1).toLowerCase(Locale.ROOT).trim();
    }
}

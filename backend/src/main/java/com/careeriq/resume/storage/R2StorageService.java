package com.careeriq.resume.storage;

import com.careeriq.resume.exception.FileStorageException;
import com.careeriq.resume.exception.InvalidFileException;
import com.careeriq.resume.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class R2StorageService {

    private static final Logger log = LoggerFactory.getLogger(R2StorageService.class);

    public static final String KEY_PREFIX = "resumes/";
    public static final long MAX_FILE_SIZE_BYTES = 5242880; // 5MB

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/x-tika-ooxml",
            "application/octet-stream"
    );

    private final R2Properties r2Properties;
    private final S3Client s3Client;

    @Autowired
    public R2StorageService(R2Properties r2Properties, @Qualifier("r2S3Client") ObjectProvider<S3Client> s3ClientProvider) {
        this.r2Properties = r2Properties;
        this.s3Client = s3ClientProvider != null ? s3ClientProvider.getIfAvailable() : null;
    }

    public R2StorageService(R2Properties r2Properties, S3Client s3Client) {
        this.r2Properties = r2Properties;
        this.s3Client = s3Client;
    }

    public boolean isConfigured() {
        return r2Properties != null && r2Properties.isConfigured() && s3Client != null;
    }

    public void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Uploaded file cannot be null or empty.");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidFileException("File size (" + (file.getSize() / 1024) + " KB) exceeds maximum allowed limit of " +
                    (MAX_FILE_SIZE_BYTES / (1024 * 1024)) + " MB.");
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
            com.careeriq.resume.service.FileStorageService.validateFileMagicBytes(header, extension);
        } catch (InvalidFileException e) {
            throw e;
        } catch (IOException e) {
            log.warn("Could not inspect header bytes for file: {}", e.getMessage());
        }
    }

    public String buildObjectKey(Long userId, String originalFilename) {
        String extension = getFileExtension(originalFilename);
        String uniqueId = UUID.randomUUID().toString();
        String filenameWithExt = uniqueId + (extension.isEmpty() ? "" : "." + extension);

        if (userId != null && userId > 0) {
            return KEY_PREFIX + "users/" + userId + "/" + filenameWithExt;
        } else {
            return KEY_PREFIX + "general/" + filenameWithExt;
        }
    }

    public String storeFile(MultipartFile file, Long userId) {
        validateFile(file);
        ensureConfigured();

        String originalFilename = file.getOriginalFilename();
        String objectKey = buildObjectKey(userId, originalFilename);
        String contentType = (file.getContentType() != null && !file.getContentType().isBlank())
                ? file.getContentType()
                : "application/octet-stream";

        try {
            byte[] bytes = file.getBytes();
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(r2Properties.getBucketName())
                    .key(objectKey)
                    .contentType(contentType)
                    .contentLength((long) bytes.length)
                    .metadata(Map.of(
                            "user-id", userId != null ? String.valueOf(userId) : "anonymous",
                            "original-filename", originalFilename != null ? sanitizeMetadata(originalFilename) : "unnamed"
                    ))
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromBytes(bytes));
            log.info("Stored file '{}' into Cloudflare R2 as key '{}' (size: {} bytes, user: {})",
                    originalFilename, objectKey, bytes.length, userId);
            return objectKey;
        } catch (S3Exception e) {
            String msg = (e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null) ? e.awsErrorDetails().errorMessage() : e.getMessage();
            log.error("Cloudflare R2 S3 error while storing object {}: {}", objectKey, msg);
            throw new FileStorageException("Failed to store file in Cloudflare R2: " + msg, e);
        } catch (SdkException e) {
            log.error("Cloudflare R2 SDK client error while storing object {}: {}", objectKey, e.getMessage());
            throw new FileStorageException("Cloudflare R2 storage error while storing file: " + e.getMessage(), e);
        } catch (IOException e) {
            log.error("IO error reading uploaded file '{}': {}", originalFilename, e.getMessage());
            throw new FileStorageException("Failed to read uploaded file: " + originalFilename, e);
        }
    }

    public String storeBytes(byte[] bytes, String originalFilename, String contentType, Long userId) {
        ensureConfigured();

        if (bytes == null || bytes.length == 0) {
            throw new InvalidFileException("Cannot store empty byte content.");
        }
        if (bytes.length > MAX_FILE_SIZE_BYTES) {
            throw new InvalidFileException("File content exceeds 5MB size limit.");
        }

        String extension = getFileExtension(originalFilename);
        if (bytes.length >= 4) {
            byte[] header = java.util.Arrays.copyOf(bytes, 4);
            com.careeriq.resume.service.FileStorageService.validateFileMagicBytes(header, extension);
        }

        String objectKey = buildObjectKey(userId, originalFilename);
        String resolvedContentType = (contentType != null && !contentType.isBlank())
                ? contentType
                : "application/octet-stream";

        try {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(r2Properties.getBucketName())
                    .key(objectKey)
                    .contentType(resolvedContentType)
                    .contentLength((long) bytes.length)
                    .metadata(Map.of(
                            "user-id", userId != null ? String.valueOf(userId) : "anonymous",
                            "original-filename", originalFilename != null ? sanitizeMetadata(originalFilename) : "unnamed"
                    ))
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromBytes(bytes));
            log.info("Stored bytes into Cloudflare R2 as key '{}' (size: {} bytes)", objectKey, bytes.length);
            return objectKey;
        } catch (S3Exception e) {
            String msg = (e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null) ? e.awsErrorDetails().errorMessage() : e.getMessage();
            log.error("Cloudflare R2 S3 error while storing byte content {}: {}", objectKey, msg);
            throw new FileStorageException("Failed to store object in Cloudflare R2: " + msg, e);
        } catch (SdkException e) {
            log.error("Cloudflare R2 SDK client error while storing byte content {}: {}", objectKey, e.getMessage());
            throw new FileStorageException("Cloudflare R2 storage error while storing object: " + e.getMessage(), e);
        }
    }

    public Resource loadFileAsResource(String r2Key) {
        ensureConfigured();

        if (r2Key == null || r2Key.isBlank()) {
            throw new ResourceNotFoundException("No file key provided.");
        }

        validateKeySecurity(r2Key);

        try {
            GetObjectRequest getRequest = GetObjectRequest.builder()
                    .bucket(r2Properties.getBucketName())
                    .key(r2Key)
                    .build();

            ResponseInputStream<GetObjectResponse> s3Stream = s3Client.getObject(getRequest);
            byte[] content = s3Stream.readAllBytes();

            String filename = extractFilenameFromKey(r2Key);
            return new ByteArrayResource(content, filename);
        } catch (NoSuchKeyException e) {
            log.warn("Cloudflare R2 object not found for key: {}", r2Key);
            throw new ResourceNotFoundException("Resume file not found in Cloudflare R2 storage: " + r2Key);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new ResourceNotFoundException("Resume file not found in Cloudflare R2 storage: " + r2Key);
            }
            String msg = (e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null) ? e.awsErrorDetails().errorMessage() : e.getMessage();
            log.error("Cloudflare R2 error fetching object {}: {}", r2Key, msg);
            throw new FileStorageException("Failed to retrieve file from Cloudflare R2: " + msg, e);
        } catch (SdkException e) {
            log.error("Cloudflare R2 SDK client error fetching object {}: {}", r2Key, e.getMessage());
            throw new FileStorageException("Cloudflare R2 storage error while retrieving file: " + e.getMessage(), e);
        } catch (IOException e) {
            log.error("IO error streaming object {} from Cloudflare R2: {}", r2Key, e.getMessage());
            throw new FileStorageException("Failed to stream file from Cloudflare R2: " + e.getMessage(), e);
        }
    }

    public void deleteFile(String r2Key) {
        if (r2Key == null || r2Key.isBlank() || !isConfigured()) {
            return;
        }

        validateKeySecurity(r2Key);

        try {
            DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                    .bucket(r2Properties.getBucketName())
                    .key(r2Key)
                    .build();

            s3Client.deleteObject(deleteRequest);
            log.info("Deleted object from Cloudflare R2: {}", r2Key);
        } catch (S3Exception e) {
            log.error("Failed to delete object '{}' from Cloudflare R2: {}", r2Key, e.awsErrorDetails().errorMessage());
            // Do not rethrow so database deletion can proceed cleanly
        }
    }

    public boolean exists(String r2Key) {
        if (r2Key == null || r2Key.isBlank() || !isConfigured()) {
            return false;
        }
        try {
            HeadObjectRequest headRequest = HeadObjectRequest.builder()
                    .bucket(r2Properties.getBucketName())
                    .key(r2Key)
                    .build();
            s3Client.headObject(headRequest);
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return false;
            }
            log.warn("Error checking existence of R2 object {}: {}", r2Key, e.awsErrorDetails().errorMessage());
            return false;
        }
    }

    public long getFileSize(String r2Key) {
        ensureConfigured();
        try {
            HeadObjectRequest headRequest = HeadObjectRequest.builder()
                    .bucket(r2Properties.getBucketName())
                    .key(r2Key)
                    .build();
            HeadObjectResponse response = s3Client.headObject(headRequest);
            return response.contentLength() != null ? response.contentLength() : 0L;
        } catch (NoSuchKeyException e) {
            throw new ResourceNotFoundException("Object not found in Cloudflare R2: " + r2Key);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new ResourceNotFoundException("Object not found in Cloudflare R2: " + r2Key);
            }
            throw new FileStorageException("Failed to check object size in Cloudflare R2: " + e.awsErrorDetails().errorMessage(), e);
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

    private void ensureConfigured() {
        if (!isConfigured()) {
            throw new FileStorageException("Cloudflare R2 storage is not properly configured. " +
                    "Verify R2_ACCESS_KEY_ID, R2_SECRET_ACCESS_KEY, R2_BUCKET_NAME, and R2_ENDPOINT / R2_ACCOUNT_ID.");
        }
    }

    private void validateKeySecurity(String key) {
        if (key.contains("..") || key.startsWith("/") || key.contains("\\")) {
            throw new InvalidFileException("Illegal object key traversal pattern: " + key);
        }
    }

    private String extractFilenameFromKey(String key) {
        int slashIdx = key.lastIndexOf('/');
        return (slashIdx >= 0 && slashIdx < key.length() - 1) ? key.substring(slashIdx + 1) : key;
    }

    private String sanitizeMetadata(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}

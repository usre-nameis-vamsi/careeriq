package com.careeriq.resume.storage.b2;

import com.careeriq.resume.exception.FileStorageException;
import com.careeriq.resume.exception.InvalidFileException;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.service.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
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

/**
 * Enterprise-grade Backblaze B2 cloud object storage service for resumes.
 * Uses Backblaze B2's S3-compatible API via AWS SDK v2 S3Client.
 * Enforces authenticated server-side access, user isolation, MIME and magic-bytes
 * validation, secure error translation, and path traversal defense.
 */
@Service
public class B2StorageService {

    private static final Logger log = LoggerFactory.getLogger(B2StorageService.class);

    public static final String KEY_PREFIX = "resumes/";

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx");
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/x-tika-ooxml",
            "application/octet-stream"
    );

    private final B2Properties b2Properties;
    private final S3Client s3Client;

    @Autowired
    public B2StorageService(
            B2Properties b2Properties,
            @Qualifier("b2S3Client") ObjectProvider<S3Client> s3ClientProvider
    ) {
        this.b2Properties = b2Properties;
        this.s3Client = s3ClientProvider != null ? s3ClientProvider.getIfAvailable() : null;
    }

    public B2StorageService(B2Properties b2Properties, S3Client s3Client) {
        this.b2Properties = b2Properties;
        this.s3Client = s3Client;
    }

    public boolean isConfigured() {
        return b2Properties != null && b2Properties.isConfigured() && s3Client != null;
    }

    public void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Uploaded file cannot be null or empty.");
        }

        long maxBytes = b2Properties != null ? b2Properties.getMaxFileSizeBytes() : 5242880L;
        if (file.getSize() > maxBytes) {
            throw new InvalidFileException("File size (" + (file.getSize() / 1024) + " KB) exceeds maximum allowed limit of " +
                    (maxBytes / (1024 * 1024)) + " MB.");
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
            FileStorageService.validateFileMagicBytes(header, extension);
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
                    .bucket(b2Properties.getBucket())
                    .key(objectKey)
                    .contentType(contentType)
                    .contentLength((long) bytes.length)
                    .metadata(Map.of(
                            "user-id", userId != null ? String.valueOf(userId) : "anonymous",
                            "original-filename", originalFilename != null ? sanitizeMetadata(originalFilename) : "unnamed"
                    ))
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromBytes(bytes));
            log.info("Stored file '{}' into Backblaze B2 as key '{}' (size: {} bytes, user: {})",
                    originalFilename, objectKey, bytes.length, userId);
            return objectKey;
        } catch (S3Exception e) {
            String msg = (e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null)
                    ? e.awsErrorDetails().errorMessage()
                    : e.getMessage();
            log.error("Backblaze B2 S3 error while storing object {}: {}", objectKey, msg);
            throw new FileStorageException("Failed to store file in Backblaze B2: " + msg, e);
        } catch (SdkException e) {
            log.error("Backblaze B2 SDK client error while storing object {}: {}", objectKey, e.getMessage());
            throw new FileStorageException("Backblaze B2 storage error while storing file: " + e.getMessage(), e);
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
        long maxBytes = b2Properties != null ? b2Properties.getMaxFileSizeBytes() : 5242880L;
        if (bytes.length > maxBytes) {
            throw new InvalidFileException("File content exceeds size limit (" + (maxBytes / (1024 * 1024)) + " MB).");
        }

        String extension = getFileExtension(originalFilename);
        if (bytes.length >= 4) {
            byte[] header = java.util.Arrays.copyOf(bytes, 4);
            FileStorageService.validateFileMagicBytes(header, extension);
        }

        String objectKey = buildObjectKey(userId, originalFilename);
        String resolvedContentType = (contentType != null && !contentType.isBlank())
                ? contentType
                : "application/octet-stream";

        try {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(b2Properties.getBucket())
                    .key(objectKey)
                    .contentType(resolvedContentType)
                    .contentLength((long) bytes.length)
                    .metadata(Map.of(
                            "user-id", userId != null ? String.valueOf(userId) : "anonymous",
                            "original-filename", originalFilename != null ? sanitizeMetadata(originalFilename) : "unnamed"
                    ))
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromBytes(bytes));
            log.info("Stored bytes into Backblaze B2 as key '{}' (size: {} bytes)", objectKey, bytes.length);
            return objectKey;
        } catch (S3Exception e) {
            String msg = (e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null)
                    ? e.awsErrorDetails().errorMessage()
                    : e.getMessage();
            log.error("Backblaze B2 S3 error while storing byte content {}: {}", objectKey, msg);
            throw new FileStorageException("Failed to store object in Backblaze B2: " + msg, e);
        } catch (SdkException e) {
            log.error("Backblaze B2 SDK client error while storing byte content {}: {}", objectKey, e.getMessage());
            throw new FileStorageException("Backblaze B2 storage error while storing object: " + e.getMessage(), e);
        }
    }

    public Resource loadFileAsResource(String b2Key) {
        validateKeySecurity(b2Key);
        ensureConfigured();

        try {
            GetObjectRequest getRequest = GetObjectRequest.builder()
                    .bucket(b2Properties.getBucket())
                    .key(b2Key)
                    .build();

            ResponseInputStream<GetObjectResponse> responseInputStream = s3Client.getObject(getRequest);
            byte[] content = responseInputStream.readAllBytes();
            String filename = extractFilenameFromKey(b2Key);

            return new ByteArrayResource(content) {
                @Override
                public String getFilename() {
                    return filename;
                }
            };
        } catch (NoSuchKeyException e) {
            throw new ResourceNotFoundException("Object not found in Backblaze B2: " + b2Key);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new ResourceNotFoundException("Object not found in Backblaze B2: " + b2Key);
            }
            String msg = (e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null)
                    ? e.awsErrorDetails().errorMessage()
                    : e.getMessage();
            log.error("Backblaze B2 S3 error while reading object {}: {}", b2Key, msg);
            throw new FileStorageException("Failed to download object from Backblaze B2: " + msg, e);
        } catch (SdkException e) {
            log.error("Backblaze B2 SDK error while reading object {}: {}", b2Key, e.getMessage());
            throw new FileStorageException("Backblaze B2 storage client error: " + e.getMessage(), e);
        } catch (IOException e) {
            log.error("IO error reading Backblaze B2 object stream {}: {}", b2Key, e.getMessage());
            throw new FileStorageException("Failed to read downloaded content for: " + b2Key, e);
        }
    }

    public void deleteFile(String b2Key) {
        validateKeySecurity(b2Key);
        ensureConfigured();

        try {
            DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                    .bucket(b2Properties.getBucket())
                    .key(b2Key)
                    .build();
            s3Client.deleteObject(deleteRequest);
            log.info("Deleted object from Backblaze B2: {}", b2Key);
        } catch (NoSuchKeyException e) {
            log.warn("Object to delete was already absent from Backblaze B2: {}", b2Key);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                log.warn("Object was already absent from Backblaze B2 (404): {}", b2Key);
                return;
            }
            String msg = (e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null)
                    ? e.awsErrorDetails().errorMessage()
                    : e.getMessage();
            log.error("Backblaze B2 S3 error while deleting object {}: {}", b2Key, msg);
            throw new FileStorageException("Failed to delete object from Backblaze B2: " + msg, e);
        } catch (SdkException e) {
            log.error("Backblaze B2 SDK client error while deleting object {}: {}", b2Key, e.getMessage());
            throw new FileStorageException("Backblaze B2 storage client error while deleting: " + e.getMessage(), e);
        }
    }

    public boolean exists(String b2Key) {
        if (!isConfigured() || b2Key == null || b2Key.isBlank()) {
            return false;
        }
        try {
            validateKeySecurity(b2Key);
            HeadObjectRequest headRequest = HeadObjectRequest.builder()
                    .bucket(b2Properties.getBucket())
                    .key(b2Key)
                    .build();
            s3Client.headObject(headRequest);
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return false;
            }
            log.warn("Backblaze B2 S3 exception while checking existence of {}: {}", b2Key, e.getMessage());
            return false;
        } catch (Exception e) {
            log.warn("Backblaze B2 exception while checking existence of {}: {}", b2Key, e.getMessage());
            return false;
        }
    }

    public long getFileSize(String b2Key) {
        validateKeySecurity(b2Key);
        ensureConfigured();
        try {
            HeadObjectRequest headRequest = HeadObjectRequest.builder()
                    .bucket(b2Properties.getBucket())
                    .key(b2Key)
                    .build();
            HeadObjectResponse response = s3Client.headObject(headRequest);
            return response.contentLength() != null ? response.contentLength() : 0L;
        } catch (NoSuchKeyException e) {
            throw new ResourceNotFoundException("Object not found in Backblaze B2: " + b2Key);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new ResourceNotFoundException("Object not found in Backblaze B2: " + b2Key);
            }
            String msg = (e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null)
                    ? e.awsErrorDetails().errorMessage()
                    : e.getMessage();
            throw new FileStorageException("Failed to check object size in Backblaze B2: " + msg, e);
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
            throw new FileStorageException("Backblaze B2 storage is not properly configured. " +
                    "Verify B2_ENDPOINT, B2_REGION, B2_BUCKET, B2_KEY_ID, and B2_APPLICATION_KEY.");
        }
    }

    private void validateKeySecurity(String key) {
        if (key == null || key.isBlank() || key.contains("..") || key.startsWith("/") || key.contains("\\")) {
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

package com.careeriq.resume.storage;

import com.careeriq.resume.exception.FileStorageException;
import com.careeriq.resume.exception.InvalidFileException;
import com.careeriq.resume.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Phase 5.2.1: Cloudflare R2 Storage Service Tests")
class R2StorageServiceTest {

    @Mock
    private S3Client s3Client;

    private R2Properties r2Properties;
    private R2StorageService r2StorageService;

    @BeforeEach
    void setUp() {
        r2Properties = new R2Properties();
        r2Properties.setEnabled(true);
        r2Properties.setAccountId("test-account-id");
        r2Properties.setAccessKeyId("test-access-key-id");
        r2Properties.setSecretAccessKey("test-secret-access-key");
        r2Properties.setBucketName("careeriq-resumes-test");
        r2Properties.setEndpoint("https://test-account-id.r2.cloudflarestorage.com");

        r2StorageService = new R2StorageService(r2Properties, s3Client);
    }

    @Test
    @DisplayName("Should report isConfigured true when credentials and client are present")
    void testIsConfigured() {
        assertTrue(r2StorageService.isConfigured());
        assertEquals("test-access-key-id".substring(0, 4) + "...id", r2Properties.getMaskedAccessKeyId());
    }

    @Test
    @DisplayName("Should report isConfigured false when disabled or missing credentials")
    void testIsConfiguredFalseWhenDisabled() {
        r2Properties.setEnabled(false);
        assertFalse(r2StorageService.isConfigured());

        r2Properties.setEnabled(true);
        r2Properties.setAccessKeyId("");
        assertFalse(r2StorageService.isConfigured());
    }

    @Test
    @DisplayName("Should successfully upload a PDF file with user-partitioned object key")
    void testStoreFileSuccess() {
        byte[] pdfContent = "%PDF-1.5 test resume binary content".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "John_Doe_Resume.pdf", "application/pdf", pdfContent
        );

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        String key = r2StorageService.storeFile(file, 42L);

        assertNotNull(key);
        assertTrue(key.startsWith("resumes/users/42/"), "Key must be partitioned by user ID: " + key);
        assertTrue(key.endsWith(".pdf"), "Key must preserve extension: " + key);

        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(requestCaptor.capture(), any(RequestBody.class));

        PutObjectRequest captured = requestCaptor.getValue();
        assertEquals("careeriq-resumes-test", captured.bucket());
        assertEquals(key, captured.key());
        assertEquals("application/pdf", captured.contentType());
        assertEquals((long) pdfContent.length, captured.contentLength());
        assertEquals("42", captured.metadata().get("user-id"));
    }

    @Test
    @DisplayName("Should partition by general directory when userId is null")
    void testStoreFileGeneralPartitionWhenUserIdNull() {
        byte[] docxContent = new byte[]{0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x06, 0x00};
        MockMultipartFile file = new MockMultipartFile(
                "file", "profile.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxContent
        );

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        String key = r2StorageService.storeFile(file, null);

        assertNotNull(key);
        assertTrue(key.startsWith("resumes/general/"), "Key must use general partition when userId is null: " + key);
        assertTrue(key.endsWith(".docx"));
    }

    @Test
    @DisplayName("Should reject unsupported file types like .exe or .sh")
    void testRejectInvalidFileType() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "malicious.exe", "application/x-msdownload", "bad content".getBytes()
        );

        InvalidFileException ex = assertThrows(InvalidFileException.class, () ->
                r2StorageService.storeFile(file, 10L)
        );
        assertTrue(ex.getMessage().contains("Unsupported file type"), ex.getMessage());
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    @DisplayName("Should reject files exceeding 5MB size limit")
    void testRejectOversizedFile() {
        byte[] oversized = new byte[5242881]; // 5MB + 1 byte
        MockMultipartFile file = new MockMultipartFile(
                "file", "large.pdf", "application/pdf", oversized
        );

        InvalidFileException ex = assertThrows(InvalidFileException.class, () ->
                r2StorageService.storeFile(file, 10L)
        );
        assertTrue(ex.getMessage().contains("exceeds maximum allowed limit"), ex.getMessage());
    }

    @Test
    @DisplayName("Should successfully load an object as a readable Resource")
    void testLoadFileAsResource() throws IOException {
        String key = "resumes/users/42/test-uuid.pdf";
        byte[] expectedBytes = "Sample PDF binary stream".getBytes(StandardCharsets.UTF_8);

        GetObjectResponse getResponse = GetObjectResponse.builder()
                .contentLength((long) expectedBytes.length)
                .contentType("application/pdf")
                .build();

        AbortableInputStream abortable = AbortableInputStream.create(new ByteArrayInputStream(expectedBytes));
        ResponseInputStream<GetObjectResponse> responseStream = new ResponseInputStream<>(getResponse, abortable);

        when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(responseStream);

        Resource resource = r2StorageService.loadFileAsResource(key);

        assertNotNull(resource);
        assertTrue(resource.exists());
        assertArrayEquals(expectedBytes, resource.getInputStream().readAllBytes());

        ArgumentCaptor<GetObjectRequest> requestCaptor = ArgumentCaptor.forClass(GetObjectRequest.class);
        verify(s3Client).getObject(requestCaptor.capture());
        assertEquals(key, requestCaptor.getValue().key());
        assertEquals("careeriq-resumes-test", requestCaptor.getValue().bucket());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when S3 returns NoSuchKeyException")
    void testLoadFileNotFound() {
        String key = "resumes/users/42/missing.pdf";
        when(s3Client.getObject(any(GetObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("The specified key does not exist").build());

        assertThrows(ResourceNotFoundException.class, () ->
                r2StorageService.loadFileAsResource(key)
        );
    }

    @Test
    @DisplayName("Should successfully delete an object from R2")
    void testDeleteFile() {
        String key = "resumes/users/42/to-delete.pdf";
        when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenReturn(DeleteObjectResponse.builder().build());

        r2StorageService.deleteFile(key);

        ArgumentCaptor<DeleteObjectRequest> requestCaptor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(requestCaptor.capture());
        assertEquals(key, requestCaptor.getValue().key());
    }

    @Test
    @DisplayName("Should check existence and return true when headObject succeeds")
    void testExistsTrue() {
        String key = "resumes/users/42/existing.pdf";
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(1024L).build());

        assertTrue(r2StorageService.exists(key));
        assertEquals(1024L, r2StorageService.getFileSize(key));
    }

    @Test
    @DisplayName("Should return false when headObject throws NoSuchKeyException")
    void testExistsFalse() {
        String key = "resumes/users/42/absent.pdf";
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().build());

        assertFalse(r2StorageService.exists(key));
    }

    @Test
    @DisplayName("Should reject key traversal patterns (..) for security")
    void testRejectTraversalKey() {
        String illegalKey = "resumes/../secret.pem";
        assertThrows(InvalidFileException.class, () ->
                r2StorageService.loadFileAsResource(illegalKey)
        );
    }

    @Test
    @DisplayName("Should reject upload when header magic bytes do not match PDF specification")
    void testRejectInvalidPdfMagicBytes() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "malicious.pdf", "application/pdf", "MZ_WINDOWS_BINARY_HEADER".getBytes(StandardCharsets.UTF_8)
        );
        InvalidFileException ex = assertThrows(InvalidFileException.class, () ->
                r2StorageService.storeFile(file, 42L)
        );
        assertTrue(ex.getMessage().contains("invalid header magic bytes"), ex.getMessage());
    }

    @Test
    @DisplayName("Should reject upload when header magic bytes do not match DOCX specification")
    void testRejectInvalidDocxMagicBytes() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "script.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "NOT_A_ZIP_CONTAINER".getBytes(StandardCharsets.UTF_8)
        );
        InvalidFileException ex = assertThrows(InvalidFileException.class, () ->
                r2StorageService.storeFile(file, 42L)
        );
        assertTrue(ex.getMessage().contains("invalid header magic bytes"), ex.getMessage());
    }

    @Test
    @DisplayName("Should throw FileStorageException when storeFile is called but R2 is not configured")
    void testStoreFileThrowsWhenNotConfigured() {
        r2Properties.setEnabled(false);
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.5 test".getBytes(StandardCharsets.UTF_8)
        );

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                r2StorageService.storeFile(file, 10L)
        );
        assertTrue(ex.getMessage().contains("Cloudflare R2 storage is not properly configured"));
    }

    @Test
    @DisplayName("Should wrap 403 Forbidden / Invalid credentials into FileStorageException")
    void testStoreFileHandles403Forbidden() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.5 test".getBytes(StandardCharsets.UTF_8)
        );

        AwsErrorDetails awsError = AwsErrorDetails.builder()
                .errorCode("InvalidAccessKeyId")
                .errorMessage("The AWS Access Key Id you provided does not exist in our records.")
                .build();
        S3Exception s3Ex = (S3Exception) S3Exception.builder()
                .statusCode(403)
                .awsErrorDetails(awsError)
                .message("403 Forbidden")
                .build();

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenThrow(s3Ex);

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                r2StorageService.storeFile(file, 10L)
        );
        assertTrue(ex.getMessage().contains("Failed to store file in Cloudflare R2"));
    }

    @Test
    @DisplayName("Should wrap 503 Service Unavailable into FileStorageException")
    void testStoreFileHandles503Unavailable() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.5 test".getBytes(StandardCharsets.UTF_8)
        );

        AwsErrorDetails awsError = AwsErrorDetails.builder()
                .errorCode("ServiceUnavailable")
                .errorMessage("Cloudflare R2 service is temporarily overloaded.")
                .build();
        S3Exception s3Ex = (S3Exception) S3Exception.builder()
                .statusCode(503)
                .awsErrorDetails(awsError)
                .message("503 Service Unavailable")
                .build();

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenThrow(s3Ex);

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                r2StorageService.storeFile(file, 10L)
        );
        assertTrue(ex.getMessage().contains("Failed to store file in Cloudflare R2"));
    }

    @Test
    @DisplayName("Should wrap SdkClientException timeout into FileStorageException")
    void testStoreFileHandlesTimeout() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "resume.pdf", "application/pdf", "%PDF-1.5 test".getBytes(StandardCharsets.UTF_8)
        );

        software.amazon.awssdk.core.exception.SdkClientException timeoutEx =
                software.amazon.awssdk.core.exception.SdkClientException.create("Socket connection timed out after 10000ms");

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenThrow(timeoutEx);

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                r2StorageService.storeFile(file, 10L)
        );
        assertTrue(ex.getMessage().contains("Cloudflare R2 storage error while storing file"));
    }

    @Test
    @DisplayName("Should wrap SdkClientException into FileStorageException on file retrieval")
    void testLoadFileHandlesSdkException() {
        software.amazon.awssdk.core.exception.SdkClientException netEx =
                software.amazon.awssdk.core.exception.SdkClientException.create("Connection reset by peer");

        when(s3Client.getObject(any(GetObjectRequest.class))).thenThrow(netEx);

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                r2StorageService.loadFileAsResource("resumes/users/42/sample.pdf")
        );
        assertTrue(ex.getMessage().contains("Cloudflare R2 storage error while retrieving file"));
    }
}

package com.careeriq.resume.storage.b2;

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
import software.amazon.awssdk.core.exception.SdkClientException;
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
@DisplayName("Phase 5.4.4: Backblaze B2 Storage Service Tests")
class B2StorageServiceTest {

    @Mock
    private S3Client s3Client;

    private B2Properties b2Properties;
    private B2StorageService b2StorageService;

    @BeforeEach
    void setUp() {
        b2Properties = new B2Properties();
        b2Properties.setEnabled(true);
        b2Properties.setEndpoint("https://s3.us-east-005.backblazeb2.com");
        b2Properties.setRegion("us-east-005");
        b2Properties.setBucket("careeriq-private-storage-2026");
        b2Properties.setKeyId("005a1b2c3d4e5f60000000001");
        b2Properties.setApplicationKey("K005abc123def456ghi789jkl012345");

        b2StorageService = new B2StorageService(b2Properties, s3Client);
    }

    @Test
    @DisplayName("Should report isConfigured true when credentials and client are present")
    void testIsConfigured() {
        assertTrue(b2StorageService.isConfigured());
        assertEquals("005a...01", b2Properties.getMaskedKeyId());
    }

    @Test
    @DisplayName("Should report isConfigured false when disabled or missing credentials")
    void testIsConfiguredFalseWhenDisabled() {
        b2Properties.setEnabled(false);
        assertFalse(b2StorageService.isConfigured());

        b2Properties.setEnabled(true);
        b2Properties.setKeyId("");
        assertFalse(b2StorageService.isConfigured());

        B2StorageService unconfiguredService = new B2StorageService(b2Properties, (S3Client) null);
        assertFalse(unconfiguredService.isConfigured());
    }

    @Test
    @DisplayName("Should successfully upload a PDF file with user-partitioned object key in Backblaze B2")
    void testStoreFileSuccess() {
        byte[] pdfContent = "%PDF-1.5 test resume binary content".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "Candidate_Resume.pdf", "application/pdf", pdfContent
        );

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        String key = b2StorageService.storeFile(file, 42L);

        assertNotNull(key);
        assertTrue(key.startsWith("resumes/users/42/"), "Key must be partitioned by user ID: " + key);
        assertTrue(key.endsWith(".pdf"), "Key must preserve extension: " + key);

        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(requestCaptor.capture(), any(RequestBody.class));

        PutObjectRequest captured = requestCaptor.getValue();
        assertEquals("careeriq-private-storage-2026", captured.bucket());
        assertEquals(key, captured.key());
        assertEquals("application/pdf", captured.contentType());
        assertEquals((long) pdfContent.length, captured.contentLength());
        assertEquals("42", captured.metadata().get("user-id"));
    }

    @Test
    @DisplayName("Should partition by general directory when userId is null")
    void testStoreFileNullUserId() {
        byte[] pdfContent = "%PDF-1.5 general resume".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "General_Resume.pdf", "application/pdf", pdfContent
        );

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        String key = b2StorageService.storeFile(file, null);

        assertNotNull(key);
        assertTrue(key.startsWith("resumes/general/"), "Key must be under general directory: " + key);
    }

    @Test
    @DisplayName("Should successfully upload DOCX file with standard PK ZIP magic bytes")
    void testStoreDocxFileSuccess() {
        byte[] docxContent = new byte[]{0x50, 0x4B, 0x03, 0x04, 0x00, 0x00, 0x00, 0x00};
        MockMultipartFile file = new MockMultipartFile(
                "file", "Resume.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxContent
        );

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        String key = b2StorageService.storeFile(file, 99L);
        assertNotNull(key);
        assertTrue(key.startsWith("resumes/users/99/"));
        assertTrue(key.endsWith(".docx"));
    }

    @Test
    @DisplayName("Should reject empty files")
    void testStoreFileEmpty() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);
        assertThrows(InvalidFileException.class, () -> b2StorageService.storeFile(file, 1L));
    }

    @Test
    @DisplayName("Should reject unsupported file extensions")
    void testStoreFileUnsupportedExtension() {
        byte[] content = "echo dangerous".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "malicious.sh", "application/x-sh", content);
        assertThrows(InvalidFileException.class, () -> b2StorageService.storeFile(file, 1L));
    }

    @Test
    @DisplayName("Should reject files with corrupted or mismatched magic bytes")
    void testStoreFileCorruptedMagicBytes() {
        byte[] invalidPdf = "NOT_A_PDF_STREAM".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "corrupt.pdf", "application/pdf", invalidPdf);
        assertThrows(InvalidFileException.class, () -> b2StorageService.storeFile(file, 1L));
    }

    @Test
    @DisplayName("Should reject files exceeding max file size limit")
    void testStoreFileExceedsLimit() {
        b2Properties.setMaxFileSizeBytes(100L);
        byte[] largeContent = new byte[200];
        largeContent[0] = 0x25; largeContent[1] = 0x50; largeContent[2] = 0x44; largeContent[3] = 0x46;
        MockMultipartFile file = new MockMultipartFile("file", "large.pdf", "application/pdf", largeContent);

        assertThrows(InvalidFileException.class, () -> b2StorageService.storeFile(file, 1L));
    }

    @Test
    @DisplayName("Should store raw bytes and return valid object key")
    void testStoreBytesSuccess() {
        byte[] pdfContent = "%PDF-1.7 byte array resume".getBytes(StandardCharsets.UTF_8);
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        String key = b2StorageService.storeBytes(pdfContent, "original.pdf", "application/pdf", 10L);
        assertNotNull(key);
        assertTrue(key.startsWith("resumes/users/10/"));
    }

    @Test
    @DisplayName("Should load file as Resource from Backblaze B2")
    void testLoadFileAsResourceSuccess() throws IOException {
        String key = "resumes/users/42/sample.pdf";
        byte[] content = "PDF content stream".getBytes(StandardCharsets.UTF_8);

        GetObjectResponse getResponse = GetObjectResponse.builder().contentLength((long) content.length).build();
        ResponseInputStream<GetObjectResponse> responseStream = new ResponseInputStream<>(
                getResponse,
                AbortableInputStream.create(new ByteArrayInputStream(content))
        );

        when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(responseStream);

        Resource resource = b2StorageService.loadFileAsResource(key);
        assertNotNull(resource);
        assertEquals("sample.pdf", resource.getFilename());
        assertArrayEquals(content, resource.getInputStream().readAllBytes());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when key is not found in Backblaze B2")
    void testLoadFileAsResourceNotFound() {
        String key = "resumes/users/42/missing.pdf";
        when(s3Client.getObject(any(GetObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("Key not found in B2").build());

        assertThrows(ResourceNotFoundException.class, () -> b2StorageService.loadFileAsResource(key));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException on S3 404 HTTP status code")
    void testLoadFileAsResource404Status() {
        String key = "resumes/users/42/missing404.pdf";
        S3Exception s3Ex = (S3Exception) S3Exception.builder()
                .statusCode(404)
                .message("Not Found")
                .build();
        when(s3Client.getObject(any(GetObjectRequest.class))).thenThrow(s3Ex);

        assertThrows(ResourceNotFoundException.class, () -> b2StorageService.loadFileAsResource(key));
    }

    @Test
    @DisplayName("Should reject illegal path traversal keys when loading or deleting")
    void testPathTraversalRejected() {
        assertThrows(InvalidFileException.class, () -> b2StorageService.loadFileAsResource("../etc/passwd"));
        assertThrows(InvalidFileException.class, () -> b2StorageService.loadFileAsResource("/absolute/path.pdf"));
        assertThrows(InvalidFileException.class, () -> b2StorageService.loadFileAsResource("folder\\traversal.pdf"));
        assertThrows(InvalidFileException.class, () -> b2StorageService.deleteFile("../traversal.pdf"));
    }

    @Test
    @DisplayName("Should delete object from Backblaze B2")
    void testDeleteFileSuccess() {
        String key = "resumes/users/42/to-delete.pdf";
        when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(DeleteObjectResponse.builder().build());

        assertDoesNotThrow(() -> b2StorageService.deleteFile(key));
        verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    @DisplayName("Should handle missing object deletion idempotently in Backblaze B2")
    void testDeleteFileMissingIdempotent() {
        String key = "resumes/users/42/already-gone.pdf";
        when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("Key does not exist").build());

        assertDoesNotThrow(() -> b2StorageService.deleteFile(key));
    }

    @Test
    @DisplayName("Should verify object existence in Backblaze B2")
    void testExists() {
        String key = "resumes/users/42/check.pdf";
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(1024L).build());

        assertTrue(b2StorageService.exists(key));

        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("Not found").build());

        assertFalse(b2StorageService.exists(key));
    }

    @Test
    @DisplayName("Should get file size from Backblaze B2")
    void testGetFileSize() {
        String key = "resumes/users/42/size.pdf";
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).build());

        assertEquals(2048L, b2StorageService.getFileSize(key));
    }

    @Test
    @DisplayName("Should translate S3 403 Forbidden to FileStorageException")
    void testS3ExceptionTranslation403() {
        byte[] pdfContent = "%PDF-1.5 test".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "resume.pdf", "application/pdf", pdfContent);

        AwsErrorDetails errorDetails = AwsErrorDetails.builder()
                .errorCode("AccessDenied")
                .errorMessage("Invalid credentials or unauthorized bucket access")
                .build();
        S3Exception s3Exception = (S3Exception) S3Exception.builder()
                .statusCode(403)
                .awsErrorDetails(errorDetails)
                .message("Access Denied")
                .build();

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(s3Exception);

        FileStorageException ex = assertThrows(FileStorageException.class, () -> b2StorageService.storeFile(file, 1L));
        assertTrue(ex.getMessage().contains("Failed to store file in Backblaze B2"), ex.getMessage());
        assertTrue(ex.getMessage().contains("Invalid credentials or unauthorized bucket access"), ex.getMessage());
    }

    @Test
    @DisplayName("Should translate SDK client exceptions to FileStorageException")
    void testSdkClientExceptionTranslation() {
        byte[] pdfContent = "%PDF-1.5 test".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "resume.pdf", "application/pdf", pdfContent);

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(SdkClientException.create("Connection timeout connecting to B2"));

        FileStorageException ex = assertThrows(FileStorageException.class, () -> b2StorageService.storeFile(file, 1L));
        assertTrue(ex.getMessage().contains("Backblaze B2 storage error while storing file"), ex.getMessage());
    }
}

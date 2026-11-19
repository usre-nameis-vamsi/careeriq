package com.careeriq.resume.service;

import com.careeriq.resume.dto.ResumeCreateRequest;
import com.careeriq.resume.dto.ResumeDetailResponse;
import com.careeriq.resume.dto.ResumeResponse;
import com.careeriq.resume.dto.ResumeUpdateRequest;
import com.careeriq.resume.entity.ExtractionStatus;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeServiceTest {

    @Mock
    private ResumeRepository resumeRepository;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private TextExtractionService textExtractionService;

    @Mock
    private DeterministicResumeParser deterministicParser;

    @Mock
    private AuthService authService;

    private ResumeService resumeService;
    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User("test@careeriq.com", "Test User", null, "password", "USER");
        sampleUser.setId(1L);

        resumeService = new ResumeService(
                resumeRepository,
                fileStorageService,
                textExtractionService,
                deterministicParser,
                authService
        );
    }

    @Test
    @DisplayName("Should register new resume successfully")
    void shouldRegisterResume() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);

        ResumeCreateRequest request = new ResumeCreateRequest(
                "Java Architect 2026",
                "Alice Wonder",
                "alice@example.com",
                "123-456-7890",
                "Backend Engineer",
                "Experienced developer",
                "Java, Spring Boot, Postgres",
                5,
                "B.S. in Computer Science"
        );

        when(resumeRepository.save(any(Resume.class))).thenAnswer(invocation -> {
            Resume r = invocation.getArgument(0);
            r.setId(10L);
            return r;
        });

        ResumeResponse response = resumeService.registerResume(request);

        assertNotNull(response);
        assertEquals(10L, response.id());
        assertEquals("Java Architect 2026", response.title());
        assertEquals("Alice Wonder", response.candidateName());
        assertEquals(ExtractionStatus.PENDING, response.extractionStatus());
        verify(resumeRepository, times(1)).save(any(Resume.class));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when resume ID does not exist")
    void shouldThrowWhenResumeNotFound() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(resumeRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> resumeService.getResumeById(999L));
    }

    @Test
    @DisplayName("Should upload file and extract text for existing resume")
    void shouldUploadFileAndExtractText() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);

        Resume existing = new Resume(
                "DevOps Resume",
                "Charlie Brown",
                "charlie@example.com",
                null,
                "DevOps Engineer",
                "Cloud specialist",
                "Kubernetes, Docker, AWS",
                4,
                "B.Tech"
        );
        existing.setId(5L);
        existing.setUser(sampleUser);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "charlie.pdf",
                "application/pdf",
                "%PDF-1.4 sample content".getBytes()
        );

        when(resumeRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(existing));
        when(fileStorageService.storeFile(file, 1L)).thenReturn("uuid-charlie.pdf");
        when(fileStorageService.getFilePath("uuid-charlie.pdf")).thenReturn(Paths.get("uploads/resumes/uuid-charlie.pdf"));
        when(fileStorageService.getFileExtension("charlie.pdf")).thenReturn("pdf");
        when(textExtractionService.extractText(any(Path.class), eq("pdf")))
                .thenReturn(TextExtractionService.ExtractionResult.success("Extracted text for Charlie Brown"));
        when(resumeRepository.save(any(Resume.class))).thenAnswer(inv -> inv.getArgument(0));

        ResumeDetailResponse response = resumeService.uploadResumeFile(5L, file);

        assertNotNull(response);
        assertEquals(5L, response.id());
        assertEquals("charlie.pdf", response.fileOriginalName());
        assertEquals(ExtractionStatus.COMPLETED, response.extractionStatus());
        assertEquals("Extracted text for Charlie Brown", response.extractedText());
        assertTrue(response.hasFile());
    }

    @Test
    @DisplayName("Should update resume metadata")
    void shouldUpdateResume() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);

        Resume existing = new Resume(
                "Old Title", "John Doe", "john@example.com", null,
                "Junior Dev", null, "Java", 1, null
        );
        existing.setId(1L);
        existing.setUser(sampleUser);

        when(resumeRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(existing));
        when(resumeRepository.save(any(Resume.class))).thenAnswer(inv -> inv.getArgument(0));

        ResumeUpdateRequest updateReq = new ResumeUpdateRequest(
                "New Title", "Johnathan Doe", "john.doe@example.com", "987-654-3210",
                "Mid-Level Dev", "Updated summary", "Java, Spring, SQL", 3, "B.S. CS"
        );

        ResumeDetailResponse updated = resumeService.updateResume(1L, updateReq);

        assertEquals("New Title", updated.title());
        assertEquals("Johnathan Doe", updated.candidateName());
        assertEquals(3, updated.experienceYears());
    }

    @Test
    @DisplayName("Should delete resume and clean up storage file")
    void shouldDeleteResumeAndFile() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);

        Resume resume = new Resume();
        resume.setId(7L);
        resume.setUser(sampleUser);
        resume.setFileStorageName("stored-file-7.pdf");

        when(resumeRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(resume));

        resumeService.deleteResume(7L);

        verify(resumeRepository, times(1)).delete(resume);
        verify(fileStorageService, times(1)).deleteFile("stored-file-7.pdf");
    }

    @Test
    @DisplayName("Should return actual resume count")
    void shouldReturnResumeCount() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);
        when(resumeRepository.countByUserId(1L)).thenReturn(14L);

        assertEquals(14L, resumeService.getResumeCount().count());
    }

    @Test
    @DisplayName("Should search resumes with criteria")
    void shouldSearchResumes() {
        when(authService.getRequiredCurrentUserEntity()).thenReturn(sampleUser);

        Resume r = new Resume("Full Stack Resume", "Dave", "dave@example.com", null, "Full Stack", null, "Java, Angular", 4, null);
        r.setId(2L);
        r.setUser(sampleUser);

        when(resumeRepository.searchUserResumes(1L, "Full Stack", null)).thenReturn(List.of(r));

        List<ResumeResponse> list = resumeService.listResumes("Full Stack", null);

        assertEquals(1, list.size());
        assertEquals("Full Stack Resume", list.get(0).title());
    }
}

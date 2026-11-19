package com.careeriq.resume.controller;

import com.careeriq.resume.dto.ResumeCreateRequest;
import com.careeriq.resume.dto.ResumeDetailResponse;
import com.careeriq.resume.dto.ResumeResponse;
import com.careeriq.resume.dto.ResumeUpdateRequest;
import com.careeriq.resume.entity.ExtractionStatus;
import com.careeriq.resume.exception.GlobalExceptionHandler;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.service.ResumeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ResumeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class ResumeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ResumeService resumeService;

    @Test
    @DisplayName("POST /api/resumes should return 201 when request is valid")
    void shouldCreateResume() throws Exception {
        ResumeCreateRequest request = new ResumeCreateRequest(
                "Senior Backend",
                "Alice Wonder",
                "alice@example.com",
                "555-0192",
                "Java Engineer",
                "Summary",
                "Java, Spring",
                5,
                "B.S."
        );

        ResumeResponse mockResponse = new ResumeResponse(
                1L, "Senior Backend", "Alice Wonder", "alice@example.com", "555-0192",
                "Java Engineer", "Summary", "Java, Spring", 5, "B.S.",
                null, null, null, ExtractionStatus.PENDING, null, false,
                Instant.now(), Instant.now()
        );

        when(resumeService.registerResume(any(ResumeCreateRequest.class))).thenReturn(mockResponse);

        mockMvc.perform(post("/api/resumes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.title").value("Senior Backend"))
                .andExpect(jsonPath("$.candidateEmail").value("alice@example.com"));
    }

    @Test
    @DisplayName("POST /api/resumes should return 400 when validation fails (invalid email, negative experience)")
    void shouldReturn400OnValidationFailure() throws Exception {
        ResumeCreateRequest invalidRequest = new ResumeCreateRequest(
                "", // blank title
                "Alice",
                "not-an-email", // invalid email
                null,
                "", // blank target role
                null,
                "", // blank skills
                -1, // negative experience
                null
        );

        mockMvc.perform(post("/api/resumes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Validation Failed"))
                .andExpect(jsonPath("$.validationErrors.candidateEmail").exists())
                .andExpect(jsonPath("$.validationErrors.title").exists())
                .andExpect(jsonPath("$.validationErrors.experienceYears").exists());
    }

    @Test
    @DisplayName("GET /api/resumes/{id} should return 404 when resume does not exist")
    void shouldReturn404WhenNotFound() throws Exception {
        when(resumeService.getResumeById(999L)).thenThrow(new ResourceNotFoundException("Resume not found with ID: 999"));

        mockMvc.perform(get("/api/resumes/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Resume not found with ID: 999"));
    }

    @Test
    @DisplayName("GET /api/resumes should list resumes")
    void shouldListResumes() throws Exception {
        ResumeResponse r = new ResumeResponse(
                1L, "Title", "Name", "email@test.com", null, "Role",
                null, "Skills", 2, null, null, null, null,
                ExtractionStatus.PENDING, null, false, Instant.now(), Instant.now()
        );

        when(resumeService.listResumes(null, null)).thenReturn(List.of(r));

        mockMvc.perform(get("/api/resumes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Title"));
    }

    @Test
    @DisplayName("GET /api/resumes/count should return total count")
    void shouldReturnCount() throws Exception {
        when(resumeService.getResumeCount()).thenReturn(new com.careeriq.resume.dto.ResumeCountResponse(7L));

        mockMvc.perform(get("/api/resumes/count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(7L));
    }

    @Test
    @DisplayName("DELETE /api/resumes/{id} should return 204")
    void shouldDeleteResume() throws Exception {
        doNothing().when(resumeService).deleteResume(1L);

        mockMvc.perform(delete("/api/resumes/1"))
                .andExpect(status().isNoContent());

        verify(resumeService, times(1)).deleteResume(1L);
    }

    @Test
    @DisplayName("POST /api/resumes/{id}/upload should upload file and return detail response")
    void shouldUploadResumeFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "resume.pdf",
                "application/pdf",
                "%PDF-1.4 sample content".getBytes()
        );

        ResumeDetailResponse detail = new ResumeDetailResponse(
                1L, "Title", "Name", "email@test.com", null, "Role",
                null, "Skills", 2, null, "resume.pdf", "application/pdf",
                (long) file.getSize(), ExtractionStatus.COMPLETED,
                "Extracted text content", null, true, Instant.now(), Instant.now()
        );

        when(resumeService.uploadResumeFile(eq(1L), any())).thenReturn(detail);

        mockMvc.perform(multipart("/api/resumes/1/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileOriginalName").value("resume.pdf"))
                .andExpect(jsonPath("$.extractionStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.extractedText").value("Extracted text content"));
    }

    @Test
    @DisplayName("GET /api/resumes/{id}/download should download file with attachment header")
    void shouldDownloadFile() throws Exception {
        ByteArrayResource resource = new ByteArrayResource("%PDF-1.4 dummy content".getBytes());
        ResumeService.DownloadableFile downloadable = new ResumeService.DownloadableFile(
                resource, "my_resume.pdf", "application/pdf"
        );

        when(resumeService.getDownloadableFile(1L)).thenReturn(downloadable);

        mockMvc.perform(get("/api/resumes/1/download"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("my_resume.pdf")))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }
}

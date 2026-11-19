package com.careeriq.resume.service;

import com.careeriq.resume.dto.*;
import com.careeriq.resume.entity.ExtractionStatus;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class ResumeService {

    private static final Logger log = LoggerFactory.getLogger(ResumeService.class);

    private final ResumeRepository resumeRepository;
    private final FileStorageService fileStorageService;
    private final TextExtractionService textExtractionService;
    private final DeterministicResumeParser deterministicParser;
    private final AuthService authService;

    public ResumeService(ResumeRepository resumeRepository,
                         FileStorageService fileStorageService,
                         TextExtractionService textExtractionService,
                         DeterministicResumeParser deterministicParser,
                         AuthService authService) {
        this.resumeRepository = resumeRepository;
        this.fileStorageService = fileStorageService;
        this.textExtractionService = textExtractionService;
        this.deterministicParser = deterministicParser;
        this.authService = authService;
    }

    public ResumeResponse registerResume(ResumeCreateRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();

        // Rapid resubmission debounce check (within 3 seconds)
        Optional<Resume> recentOpt = resumeRepository.findFirstByUserIdOrderByCreatedAtDesc(currentUser.getId());
        if (recentOpt.isPresent()) {
            Resume recent = recentOpt.get();
            if (recent.getCreatedAt() != null) {
                long millisDiff = Math.abs(Duration.between(recent.getCreatedAt(), Instant.now()).toMillis());
                if (millisDiff < 3000) {
                    boolean emailMatches = Objects.equals(recent.getCandidateEmail(), request.candidateEmail());
                    boolean roleMatches = Objects.equals(recent.getTargetRole(), request.targetRole());
                    boolean titleMatches = Objects.equals(recent.getTitle(), request.title());
                    if (emailMatches && roleMatches && titleMatches) {
                        log.warn("Debounced duplicate manual resume registration within {}ms for user ID: {}, resume ID: {}",
                                millisDiff, currentUser.getId(), recent.getId());
                        return ResumeResponse.fromEntity(recent);
                    }
                }
            }
        }

        Resume resume = new Resume(
                request.title(),
                request.candidateName(),
                request.candidateEmail(),
                request.candidatePhone(),
                request.targetRole(),
                request.summary(),
                request.skills(),
                request.experienceYears(),
                request.education()
        );
        resume.setUser(currentUser);
        resume.setExtractionStatus(ExtractionStatus.PENDING);
        Resume saved = resumeRepository.save(resume);
        log.info("Registered resume metadata with ID: {}", saved.getId());
        return ResumeResponse.fromEntity(saved);
    }

    public ResumeDetailResponse registerResumeWithFile(ResumeCreateRequest request, MultipartFile file) {
        User currentUser = authService.getRequiredCurrentUserEntity();

        // Rapid resubmission debounce check (within 3 seconds)
        Optional<Resume> recentOpt = resumeRepository.findFirstByUserIdOrderByCreatedAtDesc(currentUser.getId());
        if (recentOpt.isPresent()) {
            Resume recent = recentOpt.get();
            if (recent.getCreatedAt() != null) {
                long millisDiff = Math.abs(Duration.between(recent.getCreatedAt(), Instant.now()).toMillis());
                if (millisDiff < 3000) {
                    boolean emailMatches = Objects.equals(recent.getCandidateEmail(), request.candidateEmail());
                    boolean roleMatches = Objects.equals(recent.getTargetRole(), request.targetRole());
                    String originalName = (file != null && !file.isEmpty()) ? file.getOriginalFilename() : null;
                    boolean fileMatches = Objects.equals(recent.getFileOriginalName(), originalName);
                    if (emailMatches && roleMatches && fileMatches) {
                        log.warn("Debounced duplicate resume upload within {}ms for user ID: {}, resume ID: {}",
                                millisDiff, currentUser.getId(), recent.getId());
                        return ResumeDetailResponse.fromEntity(recent);
                    }
                }
            }
        }

        Resume resume = new Resume(
                request.title(),
                request.candidateName(),
                request.candidateEmail(),
                request.candidatePhone(),
                request.targetRole(),
                request.summary(),
                request.skills(),
                request.experienceYears(),
                request.education()
        );
        resume.setUser(currentUser);

        String storageFileName = null;
        if (file != null && !file.isEmpty()) {
            storageFileName = fileStorageService.storeFile(file, currentUser.getId());
            resume.setFileStorageName(storageFileName);
            resume.setFileOriginalName(file.getOriginalFilename());
            resume.setFileContentType(file.getContentType());
            resume.setFileSizeBytes(file.getSize());

            // Extract text from stored file or directly from input stream
            Path filePath = fileStorageService.getFilePath(storageFileName);
            String extension = fileStorageService.getFileExtension(file.getOriginalFilename());
            TextExtractionService.ExtractionResult result;
            if (filePath != null) {
                result = textExtractionService.extractText(filePath, extension);
            } else {
                try (java.io.InputStream is = file.getInputStream()) {
                    result = textExtractionService.extractText(is, extension);
                } catch (java.io.IOException e) {
                    result = TextExtractionService.ExtractionResult.failed("Failed to read file stream: " + e.getMessage());
                }
            }

            resume.setExtractedText(result.text());
            resume.setExtractionStatus(result.status());
            resume.setExtractionError(result.message());
        } else {
            resume.setExtractionStatus(ExtractionStatus.PENDING);
        }

        Resume saved = resumeRepository.save(resume);
        log.info("Registered resume and file with ID: {}", saved.getId());
        return ResumeDetailResponse.fromEntity(saved);
    }

    public ResumeDetailResponse uploadResumeFile(Long resumeId, MultipartFile file) {
        return uploadFileForResume(resumeId, file);
    }

    public ResumeDetailResponse uploadFileForResume(Long resumeId, MultipartFile file) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));

        String oldStorageName = resume.getFileStorageName();
        String newStorageName = fileStorageService.storeFile(file, currentUser.getId());

        resume.setFileStorageName(newStorageName);
        resume.setFileOriginalName(file.getOriginalFilename());
        resume.setFileContentType(file.getContentType());
        resume.setFileSizeBytes(file.getSize());

        Path filePath = fileStorageService.getFilePath(newStorageName);
        String extension = fileStorageService.getFileExtension(file.getOriginalFilename());
        TextExtractionService.ExtractionResult result;
        if (filePath != null) {
            result = textExtractionService.extractText(filePath, extension);
        } else {
            try (java.io.InputStream is = file.getInputStream()) {
                result = textExtractionService.extractText(is, extension);
            } catch (java.io.IOException e) {
                result = TextExtractionService.ExtractionResult.failed("Failed to read file stream: " + e.getMessage());
            }
        }

        resume.setExtractedText(result.text());
        resume.setExtractionStatus(result.status());
        resume.setExtractionError(result.message());

        Resume updated = resumeRepository.save(resume);

        if (oldStorageName != null && !oldStorageName.equals(newStorageName)) {
            fileStorageService.deleteFile(oldStorageName);
        }

        log.info("Uploaded and extracted file for resume ID: {}", resumeId);
        return ResumeDetailResponse.fromEntity(updated);
    }

    public ParsedResumePreviewDto previewAndExtract(MultipartFile file) {
        fileStorageService.validateFile(file);

        String extension = fileStorageService.getFileExtension(file.getOriginalFilename());
        TextExtractionService.ExtractionResult result;
        try (java.io.InputStream is = file.getInputStream()) {
            result = textExtractionService.extractText(is, extension);
        } catch (java.io.IOException e) {
            result = TextExtractionService.ExtractionResult.failed("Failed to read file stream for preview: " + e.getMessage());
        }

        DeterministicResumeParser.ParsedCandidateData parsed =
                deterministicParser.parse(result.text(), file.getOriginalFilename());

        String suggestedTitle = parsed.candidateName() + " — " + parsed.targetRole();

        return new ParsedResumePreviewDto(
                suggestedTitle,
                parsed.candidateName(),
                parsed.candidateEmail(),
                parsed.candidatePhone(),
                parsed.targetRole(),
                parsed.summary(),
                parsed.skills(),
                parsed.experienceYears(),
                parsed.education(),
                result.text(),
                file.getOriginalFilename(),
                file.getSize(),
                file.getContentType(),
                result.status(),
                result.message()
        );
    }

    @Transactional(readOnly = true)
    public List<ResumeResponse> listResumes(String search, ExtractionStatus status) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;

        List<Resume> list = resumeRepository.searchUserResumes(currentUser.getId(), cleanSearch, status);
        return list.stream().map(ResumeResponse::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public ResumeDetailResponse getResumeById(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Resume resume = resumeRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + id));
        return ResumeDetailResponse.fromEntity(resume);
    }

    public ResumeDetailResponse updateResume(Long id, ResumeUpdateRequest request) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Resume resume = resumeRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + id));

        resume.setTitle(request.title());
        resume.setCandidateName(request.candidateName());
        resume.setCandidateEmail(request.candidateEmail());
        resume.setCandidatePhone(request.candidatePhone());
        resume.setTargetRole(request.targetRole());
        resume.setSummary(request.summary());
        resume.setSkills(request.skills());
        resume.setExperienceYears(request.experienceYears());
        resume.setEducation(request.education());

        Resume saved = resumeRepository.save(resume);
        log.info("Updated resume metadata for ID: {}", id);
        return ResumeDetailResponse.fromEntity(saved);
    }

    public void deleteResume(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Resume resume = resumeRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + id));

        String fileStorageName = resume.getFileStorageName();
        resumeRepository.delete(resume);
        log.info("Deleted resume record from database with ID: {}", id);

        if (fileStorageName != null && !fileStorageName.isBlank()) {
            fileStorageService.deleteFile(fileStorageName);
        }
    }

    @Transactional(readOnly = true)
    public ResumeCountResponse getResumeCount() {
        User currentUser = authService.getRequiredCurrentUserEntity();
        long count = resumeRepository.countByUserId(currentUser.getId());
        return new ResumeCountResponse(count);
    }

    @Transactional(readOnly = true)
    public record DownloadableFile(Resource resource, String originalFilename, String contentType) {}

    @Transactional(readOnly = true)
    public DownloadableFile getDownloadableFile(Long id) {
        User currentUser = authService.getRequiredCurrentUserEntity();
        Resume resume = resumeRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + id));

        if (resume.getFileStorageName() == null || resume.getFileStorageName().isBlank()) {
            throw new ResourceNotFoundException("No document file attached to resume ID: " + id);
        }

        Resource resource = fileStorageService.loadFileAsResource(resume.getFileStorageName());
        return new DownloadableFile(
                resource,
                resume.getFileOriginalName(),
                resume.getFileContentType()
        );
    }
}

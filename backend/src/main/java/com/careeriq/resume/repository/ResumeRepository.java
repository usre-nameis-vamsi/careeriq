package com.careeriq.resume.repository;

import com.careeriq.resume.entity.ExtractionStatus;
import com.careeriq.resume.entity.Resume;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeRepository extends JpaRepository<Resume, Long> {

    @Query("SELECT r FROM Resume r WHERE " +
           "(:status IS NULL OR r.extractionStatus = :status) AND " +
           "(:search IS NULL OR :search = '' OR " +
           "LOWER(r.title) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.candidateName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.targetRole) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.skills) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY r.createdAt DESC")
    List<Resume> searchResumes(@Param("search") String search,
                               @Param("status") ExtractionStatus status);

    @Query("SELECT r FROM Resume r WHERE " +
           "(:userId IS NULL OR r.user.id = :userId) AND " +
           "(:status IS NULL OR r.extractionStatus = :status) AND " +
           "(:search IS NULL OR :search = '' OR " +
           "LOWER(r.title) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.candidateName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.targetRole) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.skills) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY r.createdAt DESC")
    List<Resume> searchUserResumes(@Param("userId") Long userId,
                                   @Param("search") String search,
                                   @Param("status") ExtractionStatus status);

    @Query("SELECT r FROM Resume r WHERE " +
           "(:status IS NULL OR r.extractionStatus = :status) AND " +
           "(:search IS NULL OR :search = '' OR " +
           "LOWER(r.title) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.candidateName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.targetRole) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(r.skills) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Resume> searchResumesPaged(@Param("search") String search,
                                    @Param("status") ExtractionStatus status,
                                    Pageable pageable);

    Optional<Resume> findByIdAndUserId(Long id, Long userId);

    Optional<Resume> findFirstByUserIdOrderByCreatedAtDesc(Long userId);

    List<Resume> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserId(Long userId);

    @Query("SELECT r FROM Resume r WHERE r.fileStorageName IS NOT NULL AND TRIM(r.fileStorageName) <> ''")
    List<Resume> findAllWithFile();
}

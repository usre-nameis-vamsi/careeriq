package com.careeriq.application.repository;

import com.careeriq.application.entity.Application;
import com.careeriq.application.entity.ApplicationStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationRepository extends JpaRepository<Application, Long> {

    @Query("SELECT a FROM Application a WHERE " +
           "(:company IS NULL OR :company = '' OR LOWER(a.companyName) LIKE LOWER(CONCAT('%', :company, '%')) OR LOWER(a.jobTitle) LIKE LOWER(CONCAT('%', :company, '%'))) AND " +
           "(:stage IS NULL OR a.currentStage = :stage) " +
           "ORDER BY a.createdAt DESC")
    List<Application> searchApplications(@Param("company") String company,
                                         @Param("stage") ApplicationStage stage);

    @Query("SELECT a FROM Application a WHERE " +
           "(:userId IS NULL OR a.user.id = :userId) AND " +
           "(:company IS NULL OR :company = '' OR LOWER(a.companyName) LIKE LOWER(CONCAT('%', :company, '%')) OR LOWER(a.jobTitle) LIKE LOWER(CONCAT('%', :company, '%'))) AND " +
           "(:stage IS NULL OR a.currentStage = :stage) " +
           "ORDER BY a.createdAt DESC")
    List<Application> searchUserApplications(@Param("userId") Long userId,
                                             @Param("company") String company,
                                             @Param("stage") ApplicationStage stage);

    List<Application> findAllByOrderByCreatedAtDesc();

    List<Application> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT a FROM Application a LEFT JOIN FETCH a.job WHERE a.user.id = :userId ORDER BY a.createdAt DESC")
    List<Application> findByUserIdWithJobOrderByCreatedAtDesc(@Param("userId") Long userId);

    @Query("SELECT LOWER(a.jobUrl) FROM Application a WHERE a.user.id = :userId AND a.jobUrl IS NOT NULL")
    List<String> findAppliedJobUrlsByUserId(@Param("userId") Long userId);

    Optional<Application> findByUserIdAndJobId(Long userId, Long jobId);

    @Query("SELECT a FROM Application a WHERE a.user.id = :userId AND LOWER(a.jobUrl) = LOWER(:jobUrl)")
    Optional<Application> findByUserIdAndJobUrl(@Param("userId") Long userId, @Param("jobUrl") String jobUrl);

    Optional<Application> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    long countByCurrentStage(ApplicationStage stage);

    @Query("SELECT COUNT(a) FROM Application a WHERE a.user.id = :userId AND a.currentStage NOT IN (com.careeriq.application.entity.ApplicationStage.REJECTED, com.careeriq.application.entity.ApplicationStage.WITHDRAWN)")
    long countActiveApplicationsForUser(@Param("userId") Long userId);

    @Query("SELECT COUNT(a) FROM Application a WHERE a.user.id = :userId AND a.currentStage IN :stages")
    long countByUserIdAndCurrentStageIn(@Param("userId") Long userId, @Param("stages") Collection<ApplicationStage> stages);

    @Query("SELECT a.currentStage, COUNT(a) FROM Application a GROUP BY a.currentStage")
    List<Object[]> countApplicationsByStage();

    @Query("SELECT a.currentStage, COUNT(a) FROM Application a WHERE a.user.id = :userId GROUP BY a.currentStage")
    List<Object[]> countApplicationsByStageForUser(@Param("userId") Long userId);
}

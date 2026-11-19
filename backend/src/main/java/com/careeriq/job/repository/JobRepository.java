package com.careeriq.job.repository;

import com.careeriq.job.entity.Job;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {

    @Query("SELECT j FROM Job j WHERE " +
           "(:query IS NULL OR :query = '' OR " +
           "LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.company) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.requiredSkills) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.description) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:employmentType IS NULL OR :employmentType = '' OR UPPER(:employmentType) = 'ALL' OR LOWER(j.employmentType) LIKE LOWER(CONCAT('%', :employmentType, '%'))) AND " +
           "(:location IS NULL OR :location = '' OR " +
           " (LOWER(:location) = 'india' AND (LOWER(j.location) LIKE '%india%' OR LOWER(j.location) LIKE '%bengaluru%' OR LOWER(j.location) LIKE '%bangalore%' OR LOWER(j.location) LIKE '%hyderabad%' OR LOWER(j.location) LIKE '%chennai%' OR LOWER(j.location) LIKE '%mumbai%' OR LOWER(j.location) LIKE '%pune%' OR LOWER(j.location) LIKE '%delhi%' OR LOWER(j.location) LIKE '%noida%' OR LOWER(j.location) LIKE '%gurgaon%' OR LOWER(j.location) LIKE '%remote%')) OR " +
           " LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:experienceLevel IS NULL OR :experienceLevel = '' OR UPPER(:experienceLevel) = 'ALL' OR LOWER(j.experienceLevel) LIKE LOWER(CONCAT('%', :experienceLevel, '%'))) " +
           "ORDER BY j.postedDate DESC")
    List<Job> searchJobs(@Param("query") String query,
                         @Param("employmentType") String employmentType,
                         @Param("location") String location,
                         @Param("experienceLevel") String experienceLevel);

    @Query("SELECT j FROM Job j WHERE (j.user.id = :userId OR j.user IS NULL) AND " +
           "(:query IS NULL OR :query = '' OR " +
           "LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.company) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.requiredSkills) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.description) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:employmentType IS NULL OR :employmentType = '' OR UPPER(:employmentType) = 'ALL' OR LOWER(j.employmentType) LIKE LOWER(CONCAT('%', :employmentType, '%'))) AND " +
           "(:location IS NULL OR :location = '' OR " +
           " (LOWER(:location) = 'india' AND (LOWER(j.location) LIKE '%india%' OR LOWER(j.location) LIKE '%bengaluru%' OR LOWER(j.location) LIKE '%bangalore%' OR LOWER(j.location) LIKE '%hyderabad%' OR LOWER(j.location) LIKE '%chennai%' OR LOWER(j.location) LIKE '%mumbai%' OR LOWER(j.location) LIKE '%pune%' OR LOWER(j.location) LIKE '%delhi%' OR LOWER(j.location) LIKE '%noida%' OR LOWER(j.location) LIKE '%gurgaon%' OR LOWER(j.location) LIKE '%remote%')) OR " +
           " LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:experienceLevel IS NULL OR :experienceLevel = '' OR UPPER(:experienceLevel) = 'ALL' OR LOWER(j.experienceLevel) LIKE LOWER(CONCAT('%', :experienceLevel, '%'))) " +
           "ORDER BY j.postedDate DESC")
    List<Job> searchUserJobs(@Param("userId") Long userId,
                             @Param("query") String query,
                             @Param("employmentType") String employmentType,
                             @Param("location") String location,
                             @Param("experienceLevel") String experienceLevel);

    Optional<Job> findByIdAndUserId(Long id, Long userId);

    @Query("SELECT j FROM Job j WHERE j.id = :id AND (j.user.id = :userId OR j.user IS NULL)")
    Optional<Job> findAccessibleJobById(@Param("id") Long id, @Param("userId") Long userId);

    long countByUserId(Long userId);

    @Query("SELECT COUNT(j) FROM Job j WHERE (j.user.id = :userId OR j.user IS NULL)")
    long countAccessibleJobsForUser(@Param("userId") Long userId);

    Optional<Job> findByProviderNameAndExternalJobId(String providerName, String externalJobId);

    Optional<Job> findByCanonicalUrl(String canonicalUrl);

    List<Job> findTop50ByJobStatusOrderByPostedDateDesc(String jobStatus);

    long countByStatus(String status);
}

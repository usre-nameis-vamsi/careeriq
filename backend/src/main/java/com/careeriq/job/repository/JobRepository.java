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
           "(:workArrangement IS NULL OR :workArrangement = '' OR UPPER(:workArrangement) = 'ALL' OR " +
           " (UPPER(:workArrangement) = 'REMOTE' AND (UPPER(j.workArrangement) = 'REMOTE' OR LOWER(j.location) LIKE '%remote%')) OR " +
           " (UPPER(:workArrangement) = 'HYBRID' AND UPPER(j.workArrangement) = 'HYBRID') OR " +
           " (UPPER(:workArrangement) = 'ONSITE' AND (UPPER(j.workArrangement) = 'ONSITE' OR UPPER(j.workArrangement) = 'ON-SITE' OR UPPER(j.workArrangement) = 'IN_OFFICE'))) AND " +
           "(:employmentType IS NULL OR :employmentType = '' OR UPPER(:employmentType) = 'ALL' OR " +
           " (LOWER(:employmentType) LIKE '%contract%' AND (LOWER(j.employmentType) LIKE '%contract%' OR LOWER(j.employmentType) LIKE '%freelance%')) OR " +
           " (LOWER(:employmentType) LIKE '%full%' AND LOWER(j.employmentType) LIKE '%full%') OR " +
           " (LOWER(:employmentType) LIKE '%part%' AND LOWER(j.employmentType) LIKE '%part%') OR " +
           " (LOWER(:employmentType) LIKE '%intern%' AND (LOWER(j.employmentType) LIKE '%intern%' OR LOWER(j.employmentType) LIKE '%trainee%' OR LOWER(j.employmentType) LIKE '%apprentice%')) OR " +
           " LOWER(j.employmentType) LIKE LOWER(CONCAT('%', :employmentType, '%'))) AND " +
           "(:location IS NULL OR :location = '' OR " +
           " (LOWER(:location) = 'india' AND (LOWER(j.location) LIKE '%india%' OR LOWER(j.location) LIKE '%bengaluru%' OR LOWER(j.location) LIKE '%bangalore%' OR LOWER(j.location) LIKE '%hyderabad%' OR LOWER(j.location) LIKE '%chennai%' OR LOWER(j.location) LIKE '%mumbai%' OR LOWER(j.location) LIKE '%pune%' OR LOWER(j.location) LIKE '%delhi%' OR LOWER(j.location) LIKE '%noida%' OR LOWER(j.location) LIKE '%gurgaon%' OR LOWER(j.location) LIKE '%remote%')) OR " +
           " LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:experienceLevel IS NULL OR :experienceLevel = '' OR UPPER(:experienceLevel) = 'ALL' OR " +
           " (LOWER(:experienceLevel) IN ('fresher', 'entry level', '0-1', '1-2') AND (LOWER(j.experienceLevel) LIKE '%fresher%' OR LOWER(j.experienceLevel) LIKE '%entry%' OR LOWER(j.experienceLevel) LIKE '%0-1%' OR LOWER(j.experienceLevel) LIKE '%1-2%' OR LOWER(j.experienceLevel) LIKE '%junior%')) OR " +
           " (LOWER(:experienceLevel) IN ('senior', 'lead') AND (LOWER(j.experienceLevel) LIKE '%senior%' OR LOWER(j.experienceLevel) LIKE '%lead%' OR LOWER(j.experienceLevel) LIKE '%staff%' OR LOWER(j.experienceLevel) LIKE '%principal%')) OR " +
           " LOWER(j.experienceLevel) LIKE LOWER(CONCAT('%', :experienceLevel, '%'))) " +
           "ORDER BY j.postedDate DESC")
    List<Job> searchJobs(@Param("query") String query,
                         @Param("workArrangement") String workArrangement,
                         @Param("employmentType") String employmentType,
                         @Param("location") String location,
                         @Param("experienceLevel") String experienceLevel);

    @Query("SELECT j FROM Job j WHERE (j.user.id = :userId OR j.user IS NULL) AND " +
           "(:query IS NULL OR :query = '' OR " +
           "LOWER(j.title) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.company) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.requiredSkills) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(j.description) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:workArrangement IS NULL OR :workArrangement = '' OR UPPER(:workArrangement) = 'ALL' OR " +
           " (UPPER(:workArrangement) = 'REMOTE' AND (UPPER(j.workArrangement) = 'REMOTE' OR LOWER(j.location) LIKE '%remote%')) OR " +
           " (UPPER(:workArrangement) = 'HYBRID' AND UPPER(j.workArrangement) = 'HYBRID') OR " +
           " (UPPER(:workArrangement) = 'ONSITE' AND (UPPER(j.workArrangement) = 'ONSITE' OR UPPER(j.workArrangement) = 'ON-SITE' OR UPPER(j.workArrangement) = 'IN_OFFICE'))) AND " +
           "(:employmentType IS NULL OR :employmentType = '' OR UPPER(:employmentType) = 'ALL' OR " +
           " (LOWER(:employmentType) LIKE '%contract%' AND (LOWER(j.employmentType) LIKE '%contract%' OR LOWER(j.employmentType) LIKE '%freelance%')) OR " +
           " (LOWER(:employmentType) LIKE '%full%' AND LOWER(j.employmentType) LIKE '%full%') OR " +
           " (LOWER(:employmentType) LIKE '%part%' AND LOWER(j.employmentType) LIKE '%part%') OR " +
           " (LOWER(:employmentType) LIKE '%intern%' AND (LOWER(j.employmentType) LIKE '%intern%' OR LOWER(j.employmentType) LIKE '%trainee%' OR LOWER(j.employmentType) LIKE '%apprentice%')) OR " +
           " LOWER(j.employmentType) LIKE LOWER(CONCAT('%', :employmentType, '%'))) AND " +
           "(:location IS NULL OR :location = '' OR " +
           " (LOWER(:location) = 'india' AND (LOWER(j.location) LIKE '%india%' OR LOWER(j.location) LIKE '%bengaluru%' OR LOWER(j.location) LIKE '%bangalore%' OR LOWER(j.location) LIKE '%hyderabad%' OR LOWER(j.location) LIKE '%chennai%' OR LOWER(j.location) LIKE '%mumbai%' OR LOWER(j.location) LIKE '%pune%' OR LOWER(j.location) LIKE '%delhi%' OR LOWER(j.location) LIKE '%noida%' OR LOWER(j.location) LIKE '%gurgaon%' OR LOWER(j.location) LIKE '%remote%')) OR " +
           " LOWER(j.location) LIKE LOWER(CONCAT('%', :location, '%'))) AND " +
           "(:experienceLevel IS NULL OR :experienceLevel = '' OR UPPER(:experienceLevel) = 'ALL' OR " +
           " (LOWER(:experienceLevel) IN ('fresher', 'entry level', '0-1', '1-2') AND (LOWER(j.experienceLevel) LIKE '%fresher%' OR LOWER(j.experienceLevel) LIKE '%entry%' OR LOWER(j.experienceLevel) LIKE '%0-1%' OR LOWER(j.experienceLevel) LIKE '%1-2%' OR LOWER(j.experienceLevel) LIKE '%junior%')) OR " +
           " (LOWER(:experienceLevel) IN ('senior', 'lead') AND (LOWER(j.experienceLevel) LIKE '%senior%' OR LOWER(j.experienceLevel) LIKE '%lead%' OR LOWER(j.experienceLevel) LIKE '%staff%' OR LOWER(j.experienceLevel) LIKE '%principal%')) OR " +
           " LOWER(j.experienceLevel) LIKE LOWER(CONCAT('%', :experienceLevel, '%'))) " +
           "ORDER BY j.postedDate DESC")
    List<Job> searchUserJobs(@Param("userId") Long userId,
                             @Param("query") String query,
                             @Param("workArrangement") String workArrangement,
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

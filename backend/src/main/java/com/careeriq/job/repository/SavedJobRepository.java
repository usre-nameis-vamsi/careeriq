package com.careeriq.job.repository;

import com.careeriq.job.entity.SavedJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SavedJobRepository extends JpaRepository<SavedJob, Long> {

    List<SavedJob> findByUserId(Long userId);

    @Query("SELECT s FROM SavedJob s JOIN FETCH s.job WHERE s.user.id = :userId")
    List<SavedJob> findByUserIdWithJob(@Param("userId") Long userId);

    @Query("SELECT s.job.id FROM SavedJob s WHERE s.user.id = :userId")
    List<Long> findJobIdsByUserId(@Param("userId") Long userId);

    long countByUserId(Long userId);

    boolean existsByUserIdAndJobId(Long userId, Long jobId);

    Optional<SavedJob> findByUserIdAndJobId(Long userId, Long jobId);

    void deleteByUserIdAndJobId(Long userId, Long jobId);

    void deleteByJobId(Long jobId);
}

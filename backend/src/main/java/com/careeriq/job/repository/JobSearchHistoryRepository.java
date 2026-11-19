package com.careeriq.job.repository;

import com.careeriq.job.entity.JobSearchHistory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobSearchHistoryRepository extends JpaRepository<JobSearchHistory, Long> {

    List<JobSearchHistory> findByUserIdOrderBySearchedAtDesc(Long userId, Pageable pageable);

    void deleteByUserId(Long userId);
}

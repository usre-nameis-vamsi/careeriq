package com.careeriq.job.service;

import com.careeriq.job.entity.JobSearchHistory;
import com.careeriq.job.repository.JobSearchHistoryRepository;
import com.careeriq.user.User;
import com.careeriq.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Dedicated service managing job search history persistence and retrieval.
 * Isolates search history write operations in independent transactions (REQUIRES_NEW)
 * to ensure that history recording cannot be tainted by or cause rollback in
 * caller transactions (e.g. read-only search aggregation).
 */
@Service
public class JobSearchHistoryService {

    private static final Logger log = LoggerFactory.getLogger(JobSearchHistoryService.class);

    private final JobSearchHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public JobSearchHistoryService(
            JobSearchHistoryRepository historyRepository,
            UserRepository userRepository) {
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
    }

    /**
     * Records a job search execution in an isolated writable transaction.
     * Uses REQUIRES_NEW propagation so this write is completely independent
     * of any caller transaction context (including read-only transactions).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public JobSearchHistory recordSearch(
            Long userId,
            String query,
            String location,
            String workArrangement,
            String experienceLevel,
            String providerUsed,
            int resultsCount) {
        if (userId == null || query == null || query.isBlank()) {
            return null;
        }

        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            log.warn("Cannot record search history: User with ID {} not found", userId);
            return null;
        }

        JobSearchHistory history = new JobSearchHistory(
                user,
                truncate(query.trim(), 255),
                truncate(location != null ? location.trim() : null, 255),
                truncate(workArrangement != null ? workArrangement.trim() : null, 50),
                truncate(experienceLevel != null ? experienceLevel.trim() : null, 50),
                truncate(providerUsed != null ? providerUsed.trim() : null, 100),
                resultsCount
        );

        JobSearchHistory saved = historyRepository.save(history);
        log.debug("Persisted search history entry ID {} for user ID {} (query: '{}', results: {})",
                saved.getId(), userId, query, resultsCount);
        return saved;
    }

    /**
     * Convenience overload accepting User entity.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public JobSearchHistory recordSearch(
            User user,
            String query,
            String location,
            String workArrangement,
            String experienceLevel,
            String providerUsed,
            int resultsCount) {
        if (user == null || user.getId() == null) {
            return null;
        }
        return recordSearch(user.getId(), query, location, workArrangement, experienceLevel, providerUsed, resultsCount);
    }

    /**
     * Retrieves search history for a user in a read-only transaction.
     */
    @Transactional(readOnly = true)
    public List<JobSearchHistory> getSearchHistory(Long userId, Pageable pageable) {
        if (userId == null) {
            return List.of();
        }
        return historyRepository.findByUserIdOrderBySearchedAtDesc(userId, pageable);
    }

    /**
     * Clears all search history for a given user.
     */
    @Transactional
    public void deleteSearchHistoryForUser(Long userId) {
        if (userId != null) {
            historyRepository.deleteByUserId(userId);
            log.info("Deleted job search history for user ID {}", userId);
        }
    }

    private String truncate(String val, int maxLen) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }
}

package com.careeriq.job.repository;

import com.careeriq.job.entity.JobMarketSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobMarketSnapshotRepository extends JpaRepository<JobMarketSnapshot, Long> {

    Optional<JobMarketSnapshot> findFirstByProviderNameOrderByLastRefreshedAtDesc(String providerName);

    Optional<JobMarketSnapshot> findFirstByOrderByLastRefreshedAtDesc();
}

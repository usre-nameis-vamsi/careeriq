package com.careeriq.job.provider;

import java.util.Optional;

public interface JobProvider {

    String getProviderId();

    String getProviderName();

    boolean isConfigured();

    JobProviderStatus getStatus();

    JobSearchResponse searchJobs(JobSearchCriteria criteria);

    Optional<JobPosting> getJobDetails(String externalJobId);
}

package com.careeriq.job.provider;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class RemotiveJobProviderTest {

    @Test
    @DisplayName("Should successfully parse and map Remotive JSON response with all fields")
    void searchJobs_successfulResponse_mapsFieldsCorrectly() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://remotive.com/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        String json = """
        {
          "job-count": 1,
          "jobs": [
            {
              "id": 999123,
              "url": "https://remotive.com/remote-jobs/dev/lead-engineer-999123",
              "title": "Lead Software Engineer",
              "company_name": "Acme Corp",
              "company_logo": "https://remotive.com/logo.png",
              "category": "Software Development",
              "tags": ["Java", "Spring Boot", "PostgreSQL"],
              "job_type": "full_time",
              "publication_date": "2026-11-01T12:00:00Z",
              "candidate_required_location": "USA Only",
              "salary": "$150k - $180k",
              "description": "<p>We are seeking a <strong>Lead Engineer</strong> with Java experience.</p>"
            }
          ]
        }
        """;

        server.expect(requestTo("https://remotive.com/api/remote-jobs?search=Java&limit=50"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        // Use custom subclass or constructor injection to inject our mock builder
        RemotiveJobProvider provider = new RemotiveJobProvider(true, "https://remotive.com/api", 5000, 5000, builder.build());

        JobSearchCriteria criteria = new JobSearchCriteria("Java", null, null, "ALL", "ALL", "ALL", 1, 10, "remotive");
        JobSearchResponse response = provider.searchJobs(criteria);

        server.verify();

        assertThat(response.totalResults()).isEqualTo(1);
        assertThat(response.isLiveFeed()).isTrue();
        assertThat(response.jobs()).hasSize(1);

        JobPosting job = response.jobs().get(0);
        assertThat(job.externalJobId()).isEqualTo("999123");
        assertThat(job.title()).isEqualTo("Lead Software Engineer");
        assertThat(job.company()).isEqualTo("Acme Corp");
        assertThat(job.location()).isEqualTo("USA Only");
        assertThat(job.workArrangement()).isEqualTo("REMOTE");
        assertThat(job.employmentType()).isEqualTo("Full-time");
        assertThat(job.salaryRange()).isEqualTo("$150k - $180k");
        assertThat(job.description()).doesNotContain("<p>", "<strong>");
        assertThat(job.description()).contains("Lead Engineer with Java experience");
        assertThat(job.requiredSkills()).contains("Java", "Spring Boot", "PostgreSQL");

        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("AVAILABLE");
        assertThat(status.httpStatus()).isEqualTo(200);
        assertThat(status.lastSuccessfulConnection()).isNotNull();
    }

    @Test
    @DisplayName("Should handle missing optional fields safely without throwing NPE")
    void searchJobs_missingOptionalFields_handlesGracefully() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://remotive.com/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        String json = """
        {
          "jobs": [
            {
              "id": 888,
              "url": null,
              "title": null,
              "company_name": null,
              "tags": null,
              "job_type": null,
              "publication_date": null,
              "candidate_required_location": null,
              "salary": null,
              "description": null
            }
          ]
        }
        """;

        server.expect(requestTo("https://remotive.com/api/remote-jobs?limit=50"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        RemotiveJobProvider provider = new RemotiveJobProvider(true, "https://remotive.com/api", 5000, 5000, builder.build());

        JobSearchCriteria criteria = new JobSearchCriteria(null, null, null, "ALL", "ALL", "ALL", 1, 10, "remotive");
        JobSearchResponse response = provider.searchJobs(criteria);

        server.verify();

        assertThat(response.totalResults()).isEqualTo(1);
        JobPosting job = response.jobs().get(0);
        assertThat(job.title()).isEqualTo("Untitled Position");
        assertThat(job.company()).isEqualTo("Company Unknown");
        assertThat(job.location()).isEqualTo("Worldwide Remote");
        assertThat(job.employmentType()).isEqualTo("Full-time");
        assertThat(job.salaryRange()).isNull();
        assertThat(job.description()).isEmpty();
        assertThat(job.requiredSkills()).isEmpty();
    }

    @Test
    @DisplayName("Should classify HTTP 429 rate limiting error")
    void searchJobs_http429RateLimit_reportsHttpErrorAndEmptyList() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://remotive.com/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        server.expect(requestTo("https://remotive.com/api/remote-jobs?limit=50"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("Rate limit exceeded"));

        RemotiveJobProvider provider = new RemotiveJobProvider(true, "https://remotive.com/api", 5000, 5000, builder.build());

        JobSearchCriteria criteria = new JobSearchCriteria(null, null, null, "ALL", "ALL", "ALL", 1, 10, "remotive");
        JobSearchResponse response = provider.searchJobs(criteria);

        server.verify();

        assertThat(response.jobs()).isEmpty();
        assertThat(response.totalResults()).isEqualTo(0);
        assertThat(response.isLiveFeed()).isFalse();

        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("ERROR");
        assertThat(status.httpStatus()).isEqualTo(429);
        assertThat(status.errorCategory()).isEqualTo("HTTP_ERROR");
        assertThat(status.lastFailureTime()).isNotNull();
    }

    @Test
    @DisplayName("Should classify HTTP 500 server error as PROVIDER_UNAVAILABLE")
    void searchJobs_http500ServerError_reportsProviderUnavailable() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://remotive.com/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        server.expect(requestTo("https://remotive.com/api/remote-jobs?limit=50"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServerError().body("Remotive internal server error"));

        RemotiveJobProvider provider = new RemotiveJobProvider(true, "https://remotive.com/api", 5000, 5000, builder.build());

        JobSearchCriteria criteria = new JobSearchCriteria(null, null, null, "ALL", "ALL", "ALL", 1, 10, "remotive");
        JobSearchResponse response = provider.searchJobs(criteria);

        server.verify();

        assertThat(response.jobs()).isEmpty();
        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("ERROR");
        assertThat(status.httpStatus()).isEqualTo(500);
        assertThat(status.errorCategory()).isEqualTo("PROVIDER_UNAVAILABLE");
    }

    @Test
    @DisplayName("Should return empty response when provider returns empty jobs array")
    void searchJobs_emptyList_returnsEmptyResponse() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://remotive.com/api");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        server.expect(requestTo("https://remotive.com/api/remote-jobs?search=NonExistentSkillQuery12345&limit=50"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"jobs\":[]}", MediaType.APPLICATION_JSON));

        RemotiveJobProvider provider = new RemotiveJobProvider(true, "https://remotive.com/api", 5000, 5000, builder.build());

        JobSearchCriteria criteria = new JobSearchCriteria("NonExistentSkillQuery12345", null, null, "ALL", "ALL", "ALL", 1, 10, "remotive");
        JobSearchResponse response = provider.searchJobs(criteria);

        server.verify();

        assertThat(response.jobs()).isEmpty();
        assertThat(response.totalResults()).isEqualTo(0);
        assertThat(response.isLiveFeed()).isTrue();
    }
}

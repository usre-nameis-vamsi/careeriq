package com.careeriq.job.provider;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AdzunaJobProviderTest {

    @Test
    @DisplayName("constructor: verify primary constructor has @Autowired annotation for Spring dependency injection")
    void primaryConstructor_hasAutowiredAnnotation() throws NoSuchMethodException {
        java.lang.reflect.Constructor<AdzunaJobProvider> ctor = AdzunaJobProvider.class.getConstructor(
                boolean.class, String.class, String.class, String.class, String.class, int.class, int.class
        );
        assertThat(ctor.isAnnotationPresent(org.springframework.beans.factory.annotation.Autowired.class)).isTrue();
    }

    @Test
    @DisplayName("isConfigured: returns true when valid appId and appKey are provided")
    void isConfigured_validCredentials_returnsTrue() {
        AdzunaJobProvider provider = new AdzunaJobProvider(
                true, "23d3108d", "554c839c2c7d028be384561b974fe026",
                "https://api.adzuna.com/v1/api", "in", 5000, 5000
        );

        assertThat(provider.isConfigured()).isTrue();
        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("AVAILABLE");
        assertThat(status.configured()).isTrue();
        assertThat(status.message()).contains("IN");
    }

    @Test
    @DisplayName("isConfigured: returns false when placeholder credentials are used")
    void isConfigured_placeholderCredentials_returnsFalse() {
        AdzunaJobProvider provider = new AdzunaJobProvider(
                true, "your_adzuna_app_id_here", "your_adzuna_app_key_here",
                "https://api.adzuna.com/v1/api", "in", 5000, 5000
        );

        assertThat(provider.isConfigured()).isFalse();
        JobProviderStatus status = provider.getStatus();
        assertThat(status.status()).isEqualTo("NOT_CONFIGURED");
        assertThat(status.configured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured: returns false when credentials are empty or null")
    void isConfigured_emptyCredentials_returnsFalse() {
        AdzunaJobProvider provider = new AdzunaJobProvider(
                true, "", "",
                "https://api.adzuna.com/v1/api", "in", 5000, 5000
        );

        assertThat(provider.isConfigured()).isFalse();
        assertThat(provider.getStatus().status()).isEqualTo("NOT_CONFIGURED");
        assertThat(provider.getStatus().missingCredentials()).contains("ADZUNA_APP_ID", "ADZUNA_APP_KEY");
    }

    @Test
    @DisplayName("searchJobs: throws IllegalStateException with clear message when not configured")
    void searchJobs_unconfigured_throwsClearException() {
        AdzunaJobProvider provider = new AdzunaJobProvider(
                true, "", "",
                "https://api.adzuna.com/v1/api", "in", 5000, 5000
        );

        assertThatThrownBy(() -> provider.searchJobs(new JobSearchCriteria("Java", "India", "in", "ALL", "ALL", "ALL", 1, 10, "adzuna")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Adzuna API credentials are not configured")
                .hasMessageContaining("ADZUNA_APP_ID")
                .hasMessageContaining("ADZUNA_APP_KEY");
    }

    @Test
    @DisplayName("buildSearchUri: preserves /v1/api and builds accurate query parameters")
    void buildSearchUri_preservesBaseUrlPathAndParams() {
        AdzunaJobProvider provider = new AdzunaJobProvider(
                true, "test-id", "test-key",
                "https://api.adzuna.com/v1/api", "in", 5000, 5000
        );

        URI uri = provider.buildSearchUri(new JobSearchCriteria("Java Developer", "Bengaluru", "in", "ALL", "ALL", "ALL", 1, 15, "adzuna"));

        String uriString = uri.toString();
        assertThat(uriString).startsWith("https://api.adzuna.com/v1/api/jobs/in/search/1");
        assertThat(uriString).contains("app_id=test-id");
        assertThat(uriString).contains("app_key=test-key");
        assertThat(uriString).contains("results_per_page=15");
        assertThat(uriString).contains("what=Java%20Developer");
        assertThat(uriString).contains("where=Bengaluru");
    }

    @Test
    @DisplayName("buildSearchUri: omits where param when location is ALL")
    void buildSearchUri_omitsWhereWhenAll() {
        AdzunaJobProvider provider = new AdzunaJobProvider(
                true, "test-id", "test-key",
                "https://api.adzuna.com/v1/api", "in", 5000, 5000
        );

        URI uriAll = provider.buildSearchUri(new JobSearchCriteria("Java", "ALL", "in", "ALL", "ALL", "ALL", 1, 10, "adzuna"));
        assertThat(uriAll.toString()).doesNotContain("where=");
    }

    @Test
    @DisplayName("searchJobs: parses and maps live Adzuna JSON response correctly")
    void searchJobs_successfulResponse_mapsFieldsCorrectly() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient mockRestClient = builder.build();

        AdzunaJobProvider provider = new AdzunaJobProvider(
                true, "test-app-id", "test-app-key",
                "https://api.adzuna.com/v1/api", "in", 5000, 5000,
                mockRestClient
        );

        String sampleJson = """
                {
                    "count": 120,
                    "results": [
                        {
                            "id": "12345",
                            "title": "Senior Java Developer",
                            "description": "Looking for <b>Spring Boot</b> and Hibernate expertise in Bangalore.",
                            "created": "2026-11-01T10:00:00Z",
                            "redirect_url": "https://www.adzuna.in/details/12345?utm_medium=api&utm_source=test",
                            "salary_min": 1800000.0,
                            "salary_max": 2400000.0,
                            "contract_type": "permanent",
                            "company": {
                                "display_name": "Infosys Technologies"
                            },
                            "location": {
                                "display_name": "Bengaluru, Karnataka"
                            },
                            "category": {
                                "label": "IT Jobs",
                                "tag": "it-jobs"
                            }
                        }
                    ]
                }
                """;

        server.expect(requestTo(org.hamcrest.Matchers.startsWith("https://api.adzuna.com/v1/api/jobs/in/search/1")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(sampleJson, MediaType.APPLICATION_JSON));

        JobSearchCriteria criteria = new JobSearchCriteria("Java", "Bengaluru", "in", "ALL", "ALL", "ALL", 1, 15, "adzuna");
        JobSearchResponse response = provider.searchJobs(criteria);

        assertThat(response).isNotNull();
        assertThat(response.totalResults()).isEqualTo(120);
        assertThat(response.isLiveFeed()).isTrue();
        assertThat(response.jobs()).hasSize(1);

        JobPosting job = response.jobs().get(0);
        assertThat(job.externalJobId()).isEqualTo("12345");
        assertThat(job.providerName()).isEqualTo("ADZUNA");
        assertThat(job.title()).isEqualTo("Senior Java Developer");
        assertThat(job.company()).isEqualTo("Infosys Technologies");
        assertThat(job.location()).isEqualTo("Bengaluru, Karnataka");
        assertThat(job.employmentType()).isEqualTo("Full-time");
        assertThat(job.salaryRange()).isEqualTo("₹18.0L - ₹24.0L");
        assertThat(job.salaryCurrency()).isEqualTo("INR");
        assertThat(job.applicationUrl()).isEqualTo("https://www.adzuna.in/details/12345?utm_medium=api&utm_source=test");
        assertThat(job.requiredSkills()).contains("IT Jobs");
        assertThat(job.description()).doesNotContain("<b>").contains("Spring Boot");

        server.verify();
    }
}

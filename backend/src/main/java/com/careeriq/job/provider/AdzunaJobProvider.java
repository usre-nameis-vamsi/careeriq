package com.careeriq.job.provider;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Component
public class AdzunaJobProvider implements JobProvider {

    private static final Logger log = LoggerFactory.getLogger(AdzunaJobProvider.class);
    private static final String PROVIDER_ID = "adzuna";
    private static final String PROVIDER_NAME = "Adzuna Job Search API";

    private final boolean enabled;
    private final String appId;
    private final String appKey;
    private final String baseUrl;
    private final String defaultCountry;
    private final RestClient restClient;

    private volatile Instant lastCheckedAt = Instant.now();
    private volatile boolean healthy = true;
    private volatile String lastErrorMessage = null;

    @Autowired
    public AdzunaJobProvider(
            @Value("${app.jobs.providers.adzuna.enabled:true}") boolean enabled,
            @Value("${app.jobs.providers.adzuna.app-id:}") String appId,
            @Value("${app.jobs.providers.adzuna.app-key:}") String appKey,
            @Value("${app.jobs.providers.adzuna.base-url:https://api.adzuna.com/v1/api}") String baseUrl,
            @Value("${app.jobs.providers.adzuna.country:in}") String defaultCountry,
            @Value("${app.jobs.providers.adzuna.connect-timeout-ms:8000}") int connectTimeout,
            @Value("${app.jobs.providers.adzuna.read-timeout-ms:15000}") int readTimeout) {
        this.enabled = enabled;
        this.appId = appId != null ? appId.trim() : "";
        this.appKey = appKey != null ? appKey.trim() : "";
        this.baseUrl = baseUrl != null && !baseUrl.isBlank() ? baseUrl.replaceAll("/+$", "") : "https://api.adzuna.com/v1/api";
        this.defaultCountry = defaultCountry != null && !defaultCountry.isBlank() ? defaultCountry.trim().toLowerCase() : "in";

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeout));
        factory.setReadTimeout(Duration.ofMillis(readTimeout));

        this.restClient = RestClient.builder()
                .baseUrl(this.baseUrl)
                .requestFactory(factory)
                .build();
    }

    // Package-private constructor for unit testing with custom RestClient
    AdzunaJobProvider(boolean enabled, String appId, String appKey, String baseUrl, String defaultCountry, int connectTimeout, int readTimeout, RestClient restClient) {
        this.enabled = enabled;
        this.appId = appId != null ? appId.trim() : "";
        this.appKey = appKey != null ? appKey.trim() : "";
        this.baseUrl = baseUrl != null && !baseUrl.isBlank() ? baseUrl.replaceAll("/+$", "") : "https://api.adzuna.com/v1/api";
        this.defaultCountry = defaultCountry != null && !defaultCountry.isBlank() ? defaultCountry.trim().toLowerCase() : "in";
        this.restClient = restClient;
    }

    @Override
    public String getProviderId() {
        return PROVIDER_ID;
    }

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }

    @Override
    public boolean isConfigured() {
        return enabled
                && appId != null && !appId.isBlank() && !appId.equalsIgnoreCase("your_adzuna_app_id_here")
                && appKey != null && !appKey.isBlank() && !appKey.equalsIgnoreCase("your_adzuna_app_key_here");
    }

    @Override
    public JobProviderStatus getStatus() {
        if (!enabled) {
            return new JobProviderStatus(
                    PROVIDER_ID,
                    PROVIDER_NAME,
                    false,
                    "DISABLED",
                    "Adzuna provider is disabled in configuration.",
                    true,
                    List.of(),
                    lastCheckedAt,
                    null,
                    null,
                    null,
                    "DISABLED"
            );
        }

        if (!isConfigured()) {
            List<String> missing = new ArrayList<>();
            if (appId.isBlank() || appId.equalsIgnoreCase("your_adzuna_app_id_here")) missing.add("ADZUNA_APP_ID");
            if (appKey.isBlank() || appKey.equalsIgnoreCase("your_adzuna_app_key_here")) missing.add("ADZUNA_APP_KEY");

            return new JobProviderStatus(
                    PROVIDER_ID,
                    PROVIDER_NAME,
                    false,
                    "NOT_CONFIGURED",
                    "Adzuna credentials are not configured. To activate live Adzuna search, obtain credentials at https://developer.adzuna.com/ and configure ADZUNA_APP_ID and ADZUNA_APP_KEY in your environment or .env file.",
                    true,
                    missing,
                    lastCheckedAt,
                    null,
                    null,
                    null,
                    "UNCONFIGURED"
            );
        }

        String statusName = healthy ? "AVAILABLE" : "ERROR";
        String message = healthy
                ? "Adzuna API connection configured and active (Country: " + defaultCountry.toUpperCase() + ")."
                : "Last Adzuna connection attempt failed: " + lastErrorMessage;

        return new JobProviderStatus(
                PROVIDER_ID,
                PROVIDER_NAME,
                true,
                statusName,
                message,
                true,
                List.of(),
                lastCheckedAt,
                healthy ? lastCheckedAt : null,
                healthy ? null : lastCheckedAt,
                healthy ? 200 : 500,
                healthy ? "NONE" : "HTTP_ERROR"
        );
    }

    @Override
    public JobSearchResponse searchJobs(JobSearchCriteria criteria) {
        if (!isConfigured()) {
            log.warn("Adzuna search requested but provider is not configured. Missing valid ADZUNA_APP_ID and ADZUNA_APP_KEY.");
            throw new IllegalStateException("Adzuna API credentials are not configured. To search live jobs via Adzuna, please configure ADZUNA_APP_ID and ADZUNA_APP_KEY in your environment or .env file.");
        }

        try {
            URI searchUri = buildSearchUri(criteria);

            AdzunaSearchApiResponse apiResponse = restClient.get()
                    .uri(searchUri)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(AdzunaSearchApiResponse.class);

            lastCheckedAt = Instant.now();
            healthy = true;
            lastErrorMessage = null;

            if (apiResponse == null || apiResponse.results == null || apiResponse.results.isEmpty()) {
                return new JobSearchResponse(List.of(), 0, criteria.page(), criteria.limit(), 0, PROVIDER_NAME, criteria.query(), true, lastCheckedAt);
            }

            List<JobPosting> jobs = apiResponse.results.stream()
                    .map(this::mapToJobPosting)
                    .toList();

            int totalResults = apiResponse.count > 0 ? apiResponse.count : jobs.size();
            int totalPages = (int) Math.ceil((double) totalResults / criteria.limit());
            if (totalPages == 0) totalPages = 1;

            return new JobSearchResponse(
                    jobs,
                    totalResults,
                    criteria.page(),
                    criteria.limit(),
                    totalPages,
                    PROVIDER_NAME,
                    criteria.query(),
                    true,
                    lastCheckedAt
            );

        } catch (Exception e) {
            String sanitizedMsg = sanitizeErrorMessage(e.getMessage());
            log.warn("Adzuna API search failed: {}", sanitizedMsg);
            healthy = false;
            lastErrorMessage = sanitizedMsg;
            lastCheckedAt = Instant.now();

            throw new RuntimeException("Adzuna API error: " + sanitizedMsg);
        }
    }

    private String sanitizeErrorMessage(String msg) {
        if (msg == null) return "Unknown error";
        String sanitized = msg;
        if (appKey != null && !appKey.isBlank()) {
            sanitized = sanitized.replace(appKey, "********");
        }
        if (appId != null && !appId.isBlank()) {
            sanitized = sanitized.replace(appId, "********");
        }
        return sanitized;
    }

    @Override
    public Optional<JobPosting> getJobDetails(String externalJobId) {
        if (!isConfigured() || externalJobId == null || externalJobId.isBlank()) {
            return Optional.empty();
        }
        try {
            JobSearchResponse response = searchJobs(new JobSearchCriteria(externalJobId, null, null, "ALL", "ALL", "ALL", 1, 10, PROVIDER_ID));
            return response.jobs().stream()
                    .filter(j -> externalJobId.equals(j.externalJobId()))
                    .findFirst();
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private JobPosting mapToJobPosting(AdzunaJobItem item) {
        String cleanDescription = item.description != null ? stripHtml(item.description) : "";
        String title = item.title != null ? stripHtml(item.title) : "Untitled Position";
        String company = item.company != null && item.company.displayName != null && !item.company.displayName.isBlank()
                ? item.company.displayName.trim()
                : "Company Confidential";
        String location = item.location != null && item.location.displayName != null && !item.location.displayName.isBlank()
                ? item.location.displayName.trim()
                : "India";

        Instant posted = Instant.now();
        if (item.created != null) {
            try {
                posted = Instant.parse(item.created);
            } catch (Exception ignored) {}
        }

        BigDecimal minSalary = item.salaryMin != null ? BigDecimal.valueOf(item.salaryMin) : null;
        BigDecimal maxSalary = item.salaryMax != null ? BigDecimal.valueOf(item.salaryMax) : minSalary;
        String currency = "in".equalsIgnoreCase(defaultCountry) ? "INR" : "USD";
        String salaryRange = null;
        if (minSalary != null) {
            if ("INR".equals(currency)) {
                double minVal = minSalary.doubleValue();
                double maxVal = maxSalary.doubleValue();
                if (minVal >= 100000) {
                    if (Double.compare(minVal, maxVal) == 0) {
                        salaryRange = String.format("₹%.1fL/yr", minVal / 100000.0);
                    } else {
                        salaryRange = String.format("₹%.1fL - ₹%.1fL", minVal / 100000.0, maxVal / 100000.0);
                    }
                } else {
                    if (Double.compare(minVal, maxVal) == 0) {
                        salaryRange = String.format("₹%,.0f/yr", minVal);
                    } else {
                        salaryRange = String.format("₹%,.0f - ₹%,.0f", minVal, maxVal);
                    }
                }
            } else {
                if (minSalary.compareTo(maxSalary) == 0) {
                    salaryRange = String.format("$%,.0f/yr", minSalary.doubleValue());
                } else {
                    salaryRange = String.format("$%,.0f - $%,.0f", minSalary.doubleValue(), maxSalary.doubleValue());
                }
            }
        }

        String safeRedirectUrl = sanitizeUrl(item.redirectUrl);

        List<String> skills = new ArrayList<>();
        if (item.category != null && item.category.label != null && !item.category.label.isBlank()) {
            skills.add(item.category.label.trim());
        }

        String employmentType = "Full-time";
        if (item.contractType != null && !item.contractType.isBlank()) {
            String ct = item.contractType.trim().toLowerCase();
            if (ct.contains("contract")) {
                employmentType = "Contract";
            } else if (ct.contains("part")) {
                employmentType = "Part-time";
            } else {
                employmentType = "Full-time";
            }
        }

        return new JobPosting(
                null,
                item.id != null ? item.id : UUID.randomUUID().toString(),
                "ADZUNA",
                title,
                company,
                location,
                "HYBRID",
                employmentType,
                "Mid-Senior",
                salaryRange,
                minSalary,
                maxSalary,
                currency,
                cleanDescription,
                skills,
                List.of(),
                safeRedirectUrl,
                safeRedirectUrl,
                null,
                posted,
                null,
                Instant.now(),
                "ACTIVE",
                false,
                false
        );
    }

    public String sanitizeUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String cleaned = url.trim()
                .replaceAll("&amp;", "&")
                .replaceAll("[\r\n\t]", "");
        if (!cleaned.regionMatches(true, 0, "http://", 0, 7) &&
            !cleaned.regionMatches(true, 0, "https://", 0, 8)) {
            return null;
        }
        if (isGenericFallbackUrl(cleaned)) {
            return null;
        }
        return cleaned;
    }

    public boolean isGenericFallbackUrl(String url) {
        if (url == null) return true;
        String lower = url.trim().toLowerCase();
        return lower.equals("https://careeriq.com/jobs")
                || lower.equals("http://careeriq.com/jobs")
                || lower.equals("https://remotive.com")
                || lower.equals("http://remotive.com")
                || lower.equals("https://remotive.com/")
                || lower.equals("http://remotive.com/")
                || lower.equals("https://api.adzuna.com")
                || lower.equals("https://www.adzuna.in")
                || lower.equals("https://www.adzuna.in/")
                || lower.equals("https://www.adzuna.com")
                || lower.equals("https://www.adzuna.com/");
    }

    public String encodeQueryParam(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return java.net.URLEncoder.encode(value.trim(), java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    public URI buildSearchUri(JobSearchCriteria criteria) {
        String country = criteria.country() != null && !criteria.country().isBlank()
                ? criteria.country().trim().toLowerCase()
                : defaultCountry;

        int page = criteria.page() > 0 ? criteria.page() : 1;
        int limit = criteria.limit() > 0 ? criteria.limit() : 15;

        String cleanBase = this.baseUrl.replaceAll("/+$", "");
        String fullPath = cleanBase + "/jobs/" + country + "/search/" + page;

        UriComponentsBuilder b = UriComponentsBuilder.fromUriString(fullPath)
                .queryParam("app_id", appId)
                .queryParam("app_key", appKey)
                .queryParam("results_per_page", limit);

        if (criteria.query() != null && !criteria.query().isBlank()) {
            b.queryParam("what", encodeQueryParam(criteria.query()));
        }
        if (criteria.location() != null && !criteria.location().isBlank()
                && !"ALL".equalsIgnoreCase(criteria.location())) {
            b.queryParam("where", encodeQueryParam(criteria.location()));
        }

        return b.build(true).toUri();
    }

    private String stripHtml(String html) {
        if (html == null) return "";
        return html.replaceAll("<[^>]*>", " ")
                .replaceAll("&nbsp;", " ")
                .replaceAll("&amp;", "&")
                .replaceAll("&lt;", "<")
                .replaceAll("&gt;", ">")
                .replaceAll("&quot;", "\"")
                .replaceAll("&#39;", "'")
                .replaceAll("\\s+", " ")
                .trim();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AdzunaSearchApiResponse {
        public int count;
        public List<AdzunaJobItem> results;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AdzunaJobItem {
        public String id;
        public String title;
        public String description;
        public String created;
        @JsonProperty("redirect_url")
        public String redirectUrl;
        @JsonProperty("salary_min")
        public Double salaryMin;
        @JsonProperty("salary_max")
        public Double salaryMax;
        @JsonProperty("contract_type")
        public String contractType;
        public AdzunaCompany company;
        public AdzunaLocation location;
        public AdzunaCategory category;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AdzunaCompany {
        @JsonProperty("display_name")
        public String displayName;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AdzunaLocation {
        @JsonProperty("display_name")
        public String displayName;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class AdzunaCategory {
        public String label;
        public String tag;
    }
}

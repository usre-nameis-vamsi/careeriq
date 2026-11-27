package com.careeriq.job.provider;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RemotiveJobProvider implements JobProvider {

    private static final Logger log = LoggerFactory.getLogger(RemotiveJobProvider.class);
    private static final String PROVIDER_ID = "remotive";
    private static final String PROVIDER_NAME = "Remotive Live Remote API";

    private final String baseUrl;
    private final boolean enabled;
    private final RestClient restClient;

    // In-memory short-lived cache (10 minutes) for rate limiting & responsive UI
    private final Map<String, CacheEntry> searchCache = new ConcurrentHashMap<>();
    private static final Duration CACHE_DURATION = Duration.ofMinutes(10);

    private volatile Instant lastCheckedAt = Instant.now();
    private volatile Instant lastSuccessfulConnection = null;
    private volatile Instant lastFailureTime = null;
    private volatile Integer lastHttpStatus = 200;
    private volatile String errorCategory = "NONE";
    private volatile boolean healthy = true;
    private volatile String lastErrorMessage = null;

    @Autowired
    public RemotiveJobProvider(
            @Value("${app.jobs.providers.remotive.enabled:true}") boolean enabled,
            @Value("${app.jobs.providers.remotive.base-url:https://remotive.com/api}") String baseUrl,
            @Value("${app.jobs.providers.remotive.connect-timeout-ms:10000}") int connectTimeout,
            @Value("${app.jobs.providers.remotive.read-timeout-ms:25000}") int readTimeout) {
        this.enabled = enabled;
        this.baseUrl = baseUrl != null && !baseUrl.isBlank() ? baseUrl.replaceAll("/+$", "") : "https://remotive.com/api";

        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(connectTimeout))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(readTimeout));

        this.restClient = RestClient.builder()
                .baseUrl(this.baseUrl)
                .requestFactory(factory)
                .defaultHeader("User-Agent", "CareerIQ-JobDiscovery/1.0 (+https://careeriq.com)")
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    // Overload for testing with custom RestClient
    RemotiveJobProvider(boolean enabled, String baseUrl, int connectTimeout, int readTimeout, RestClient restClient) {
        this.enabled = enabled;
        this.baseUrl = baseUrl != null && !baseUrl.isBlank() ? baseUrl.replaceAll("/+$", "") : "https://remotive.com/api";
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
        return enabled;
    }

    @Override
    public JobProviderStatus getStatus() {
        if (!enabled) {
            return new JobProviderStatus(
                    PROVIDER_ID,
                    PROVIDER_NAME,
                    false,
                    "DISABLED",
                    "Remotive provider is disabled in configuration.",
                    false,
                    List.of(),
                    lastCheckedAt,
                    lastSuccessfulConnection,
                    lastFailureTime,
                    null,
                    "DISABLED"
            );
        }

        String statusName = healthy ? "AVAILABLE" : "ERROR";
        String message = healthy
                ? "Live public feed operational. Connects to Remotive remote engineering and tech job board."
                : "Last connection check failed: " + (lastErrorMessage != null ? lastErrorMessage : "Unknown error");

        return new JobProviderStatus(
                PROVIDER_ID,
                PROVIDER_NAME,
                true,
                statusName,
                message,
                false,
                List.of(),
                lastCheckedAt,
                lastSuccessfulConnection,
                lastFailureTime,
                lastHttpStatus,
                errorCategory
        );
    }

    @Override
    public JobSearchResponse searchJobs(JobSearchCriteria criteria) {
        if (!enabled) {
            return new JobSearchResponse(List.of(), 0, criteria.page(), criteria.limit(), 0, PROVIDER_NAME, criteria.query(), false, Instant.now());
        }

        String cacheKey = (criteria.query() != null ? criteria.query().trim().toLowerCase() : "")
                + "|" + (criteria.location() != null ? criteria.location().trim().toLowerCase() : "")
                + "|" + criteria.workArrangement()
                + "|" + criteria.employmentType()
                + "|" + criteria.experienceLevel()
                + "|" + criteria.page()
                + "|" + criteria.limit();

        CacheEntry cached = searchCache.get(cacheKey);
        if (cached != null && cached.isValid()) {
            log.debug("Returning cached Remotive search results for key: {}", cacheKey);
            return cached.response;
        }

        try {
            UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(this.baseUrl + "/remote-jobs");
            if (criteria.query() != null && !criteria.query().isBlank()) {
                builder.queryParam("search", criteria.query().trim());
            }

            // Request enough jobs to support client filtering and pagination
            int fetchLimit = Math.max(criteria.limit() * criteria.page(), 50);
            builder.queryParam("limit", fetchLimit);

            URI targetUri = builder.build().encode(java.nio.charset.StandardCharsets.UTF_8).toUri();
            log.info("Executing live search against Remotive API: {}", targetUri);

            RemotiveApiResponse apiResponse = restClient.get()
                    .uri(targetUri)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(RemotiveApiResponse.class);

            lastCheckedAt = Instant.now();
            lastSuccessfulConnection = lastCheckedAt;
            lastHttpStatus = 200;
            healthy = true;
            errorCategory = "NONE";
            lastErrorMessage = null;

            if (apiResponse == null || apiResponse.jobs == null || apiResponse.jobs.isEmpty()) {
                log.info("Remotive API returned 0 matching jobs for query: '{}'", criteria.query());
                JobSearchResponse empty = new JobSearchResponse(List.of(), 0, criteria.page(), criteria.limit(), 0, PROVIDER_NAME, criteria.query(), true, lastCheckedAt);
                searchCache.put(cacheKey, new CacheEntry(empty, Instant.now()));
                return empty;
            }

            List<JobPosting> allMapped = apiResponse.jobs.stream()
                    .filter(j -> filterMatches(j, criteria))
                    .map(this::mapToJobPosting)
                    .toList();

            int totalResults = allMapped.size();
            int totalPages = (int) Math.ceil((double) totalResults / criteria.limit());
            if (totalPages == 0) totalPages = 1;

            int fromIndex = (criteria.page() - 1) * criteria.limit();
            List<JobPosting> paged = List.of();
            if (fromIndex < totalResults) {
                int toIndex = Math.min(fromIndex + criteria.limit(), totalResults);
                paged = allMapped.subList(fromIndex, toIndex);
            }

            JobSearchResponse response = new JobSearchResponse(
                    paged,
                    totalResults,
                    criteria.page(),
                    criteria.limit(),
                    totalPages,
                    PROVIDER_NAME,
                    criteria.query(),
                    true,
                    lastCheckedAt
            );

            searchCache.put(cacheKey, new CacheEntry(response, Instant.now()));
            return response;

        } catch (Exception e) {
            classifyAndRecordError(e);
            log.warn("Remotive job discovery error [category: {}]: {}", errorCategory, e.getMessage());

            return new JobSearchResponse(
                    List.of(),
                    0,
                    criteria.page(),
                    criteria.limit(),
                    0,
                    PROVIDER_NAME,
                    criteria.query(),
                    false,
                    lastCheckedAt
            );
        }
    }

    private void classifyAndRecordError(Exception e) {
        healthy = false;
        lastFailureTime = Instant.now();
        lastCheckedAt = lastFailureTime;
        lastErrorMessage = e.getMessage();

        Throwable cause = e;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }

        if (e instanceof RestClientResponseException resEx) {
            lastHttpStatus = resEx.getStatusCode().value();
            errorCategory = resEx.getStatusCode().is5xxServerError() ? "PROVIDER_UNAVAILABLE" : "HTTP_ERROR";
        } else if (cause instanceof HttpTimeoutException || cause instanceof TimeoutException || e.getMessage().toLowerCase().contains("timed out")) {
            lastHttpStatus = 504;
            errorCategory = "TIMEOUT";
        } else if (cause instanceof HttpConnectTimeoutException) {
            lastHttpStatus = 504;
            errorCategory = "TIMEOUT";
        } else if (cause instanceof java.net.UnknownHostException) {
            lastHttpStatus = 503;
            errorCategory = "DNS_ERROR";
        } else if (cause instanceof java.net.ConnectException) {
            lastHttpStatus = 503;
            errorCategory = "NETWORK_ERROR";
        } else {
            lastHttpStatus = 500;
            errorCategory = "ERROR";
        }
    }

    @Override
    public Optional<JobPosting> getJobDetails(String externalJobId) {
        if (externalJobId == null || externalJobId.isBlank()) {
            return Optional.empty();
        }

        JobSearchResponse recent = searchJobs(new JobSearchCriteria(null, null, null, "ALL", "ALL", "ALL", 1, 50, PROVIDER_ID));
        return recent.jobs().stream()
                .filter(j -> externalJobId.equals(j.externalJobId()))
                .findFirst();
    }

    private boolean filterMatches(RemotiveJobDto job, JobSearchCriteria criteria) {
        if (criteria.query() != null && !criteria.query().isBlank()) {
            String q = criteria.query().toLowerCase().trim();
            String[] tokens = q.split("\\s+");
            String title = job.title != null ? job.title.toLowerCase() : "";
            String desc = job.description != null ? job.description.toLowerCase() : "";
            String category = job.category != null ? job.category.toLowerCase() : "";
            String company = job.companyName != null ? job.companyName.toLowerCase() : "";
            String tags = job.tags != null ? String.join(" ", job.tags).toLowerCase() : "";

            boolean matchesToken = false;
            for (String token : tokens) {
                if (token.length() >= 2) {
                    if (title.contains(token) || tags.contains(token) || category.contains(token) || company.contains(token) || desc.contains(token)) {
                        matchesToken = true;
                        break;
                    }
                }
            }
            if (!matchesToken && tokens.length > 0 && tokens[0].length() >= 2) {
                return false;
            }
        }

        if (criteria.workArrangement() != null && !"ALL".equalsIgnoreCase(criteria.workArrangement())) {
            // Remotive is 100% remote
            if ("ONSITE".equalsIgnoreCase(criteria.workArrangement()) || "HYBRID".equalsIgnoreCase(criteria.workArrangement())) {
                return false;
            }
        }

        if (criteria.employmentType() != null && !"ALL".equalsIgnoreCase(criteria.employmentType())) {
            String jt = job.jobType != null ? job.jobType.toLowerCase() : "";
            String reqType = criteria.employmentType().toLowerCase();
            if (reqType.contains("full") && !jt.contains("full")) return false;
            if (reqType.contains("contract") && !jt.contains("contract") && !jt.contains("freelance")) return false;
            if (reqType.contains("intern") && !jt.contains("intern")) return false;
            if (reqType.contains("part") && !jt.contains("part")) return false;
        }

        if (criteria.experienceLevel() != null && !"ALL".equalsIgnoreCase(criteria.experienceLevel())) {
            String exp = criteria.experienceLevel().toLowerCase().trim();
            String title = job.title != null ? job.title.toLowerCase() : "";
            if (exp.contains("fresher") || exp.contains("entry") || exp.equals("0-1") || exp.equals("1-2")) {
                if (title.contains("senior") || title.contains("sr.") || title.contains("lead") || title.contains("architect") || title.contains("principal") || title.contains("staff") || title.contains("manager")) {
                    return false;
                }
            } else if (exp.contains("senior")) {
                if (!title.contains("senior") && !title.contains("sr.") && !title.contains("lead") && !title.contains("staff") && !title.contains("principal")) {
                    return false;
                }
            } else if (exp.contains("lead")) {
                if (!title.contains("lead") && !title.contains("architect") && !title.contains("principal") && !title.contains("director") && !title.contains("manager")) {
                    return false;
                }
            }
        }

        if (criteria.location() != null && !criteria.location().isBlank() && !"ALL".equalsIgnoreCase(criteria.location())) {
            String targetLoc = criteria.location().toLowerCase().trim();
            String jobLoc = job.candidateRequiredLocation != null ? job.candidateRequiredLocation.toLowerCase() : "";
            boolean isIndiaTarget = targetLoc.contains("india") || targetLoc.contains("in")
                    || targetLoc.contains("bengaluru") || targetLoc.contains("bangalore")
                    || targetLoc.contains("hyderabad") || targetLoc.contains("chennai")
                    || targetLoc.contains("mumbai") || targetLoc.contains("pune")
                    || targetLoc.contains("delhi") || targetLoc.contains("noida")
                    || targetLoc.contains("gurgaon") || targetLoc.contains("telangana")
                    || targetLoc.contains("andhra") || targetLoc.contains("karnataka");

            if (isIndiaTarget) {
                // If candidate is looking in India/Indian hub, match jobs eligible for India, APAC, or Worldwide / Anywhere
                if (!jobLoc.contains("india") && !jobLoc.contains("worldwide") && !jobLoc.contains("anywhere") && !jobLoc.contains("apac") && !jobLoc.isBlank()) {
                    return false;
                }
            } else {
                if (!jobLoc.contains(targetLoc) && !jobLoc.contains("worldwide") && !jobLoc.contains("anywhere")) {
                    return false;
                }
            }
        }

        return true;
    }

    private JobPosting mapToJobPosting(RemotiveJobDto dto) {
        String cleanDescription = dto.description != null ? stripHtml(dto.description) : "";
        List<String> skills = dto.tags != null ? new ArrayList<>(dto.tags) : new ArrayList<>();

        Instant posted = Instant.now();
        if (dto.publicationDate != null && !dto.publicationDate.isBlank()) {
            try {
                posted = Instant.parse(dto.publicationDate);
            } catch (Exception e1) {
                try {
                    posted = OffsetDateTime.parse(dto.publicationDate, DateTimeFormatter.ISO_DATE_TIME).toInstant();
                } catch (Exception ignored) {}
            }
        }

        ParsedSalary salary = parseSalary(dto.salary);

        String companyLogo = dto.companyLogo != null && !dto.companyLogo.isBlank()
                ? dto.companyLogo
                : dto.companyLogoUrl;

        String jobUrl = sanitizeUrl(dto.url);

        return new JobPosting(
                null,
                String.valueOf(dto.id),
                "REMOTIVE",
                dto.title != null && !dto.title.isBlank() ? dto.title.trim() : "Untitled Position",
                dto.companyName != null && !dto.companyName.isBlank() ? dto.companyName.trim() : "Company Unknown",
                dto.candidateRequiredLocation != null && !dto.candidateRequiredLocation.isBlank()
                        ? dto.candidateRequiredLocation
                        : "Worldwide Remote",
                "REMOTE",
                formatJobType(dto.jobType),
                "Mid-Senior",
                dto.salary != null && !dto.salary.isBlank() ? dto.salary.trim() : null,
                salary.min,
                salary.max,
                salary.currency,
                cleanDescription,
                skills,
                List.of(),
                jobUrl,
                jobUrl,
                companyLogo,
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
                || lower.equals("http://remotive.com/");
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

    private String formatJobType(String jobType) {
        if (jobType == null) return "Full-time";
        return switch (jobType.toLowerCase()) {
            case "full_time" -> "Full-time";
            case "contract" -> "Contract";
            case "part_time" -> "Part-time";
            case "freelance" -> "Contract / Freelance";
            case "internship" -> "Internship";
            default -> "Full-time";
        };
    }

    private ParsedSalary parseSalary(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ParsedSalary(null, null, "USD");
        }
        Pattern pattern = Pattern.compile("(\\d+(?:,\\d+)?(?:\\.\\d+)?)\\s*k?", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(raw);
        List<BigDecimal> numbers = new ArrayList<>();
        while (matcher.find()) {
            try {
                String numStr = matcher.group(1).replace(",", "");
                double val = Double.parseDouble(numStr);
                if (raw.toLowerCase().contains("k") && val < 1000) {
                    val *= 1000;
                }
                numbers.add(BigDecimal.valueOf(val));
            } catch (Exception ignored) {}
        }

        BigDecimal min = !numbers.isEmpty() ? numbers.get(0) : null;
        BigDecimal max = numbers.size() > 1 ? numbers.get(1) : min;
        String currency = raw.contains("€") ? "EUR" : (raw.contains("£") ? "GBP" : "USD");

        return new ParsedSalary(min, max, currency);
    }

    private record ParsedSalary(BigDecimal min, BigDecimal max, String currency) {}

    private record CacheEntry(JobSearchResponse response, Instant timestamp) {
        boolean isValid() {
            return Duration.between(timestamp, Instant.now()).compareTo(CACHE_DURATION) < 0;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RemotiveApiResponse {
        @JsonProperty("jobs")
        public List<RemotiveJobDto> jobs;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RemotiveJobDto {
        public long id;
        public String url;
        public String title;
        @JsonProperty("company_name")
        public String companyName;
        @JsonProperty("company_logo")
        public String companyLogo;
        @JsonProperty("company_logo_url")
        public String companyLogoUrl;
        public String category;
        public List<String> tags;
        @JsonProperty("job_type")
        public String jobType;
        @JsonProperty("publication_date")
        public String publicationDate;
        @JsonProperty("candidate_required_location")
        public String candidateRequiredLocation;
        public String salary;
        public String description;
    }
}

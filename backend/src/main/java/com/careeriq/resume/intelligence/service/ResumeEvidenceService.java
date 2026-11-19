package com.careeriq.resume.intelligence.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ResumeEvidenceService {

    private static final Logger log = LoggerFactory.getLogger(ResumeEvidenceService.class);

    // Hardcoded numeric/metric pattern matching percentages, currency, and quantities with units
    // Uses lookarounds for $ and % to handle punctuation and boundary edges correctly
    private static final Pattern NUMERIC_METRIC_PATTERN = Pattern.compile(
            "(?:(?<=[\\s(]|^)\\$\\d+(?:[.,]\\d+)*(?:k|m|b|million|billion)?(?=[\\s.,;!?)]|$))|" +
            "(?:(?<=[\\s(]|^)\\d+(?:\\.\\d+)?%(?=[\\s.,;!?)]|$))|" +
            "(?:\\b\\d+(?:,\\d{3})*(?:\\.\\d+)?\\+?\\s*(?:x|times|users|requests|qps|tps|ms|milliseconds|seconds|minutes|hours|days|engineers|team members|clients|customers)\\b)",
            Pattern.CASE_INSENSITIVE
    );

    // Pattern to detect user placeholders like [insert quantifiable outcome, e.g., % faster response time]
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\[[^\\]]+\\]");

    // Pattern to detect injected project/system names: "for a Corporate Recruitment System", "for the Payment Portal", etc.
    private static final Pattern INVENTED_PROJECT_PHRASE_PATTERN = Pattern.compile(
            "(?i)\\b(?:for|on|in)\\s+(?:a|an|the)?\\s*([A-Z][a-zA-Z0-9]+(?:\\s+[A-Z][a-zA-Z0-9]+)*\\s+(?:System|Platform|Application|Portal|Tool|Service|App|Engine))\\b"
    );

    // Inflated leadership / architecture verbs map to safe, honest technical action verbs
    private static final Map<String, String> INFLATED_VERB_REPLACEMENTS = new LinkedHashMap<>();
    static {
        INFLATED_VERB_REPLACEMENTS.put("Architected", "Engineered");
        INFLATED_VERB_REPLACEMENTS.put("architected", "engineered");
        INFLATED_VERB_REPLACEMENTS.put("Spearheaded", "Engineered");
        INFLATED_VERB_REPLACEMENTS.put("spearheaded", "engineered");
        INFLATED_VERB_REPLACEMENTS.put("Orchestrated", "Implemented");
        INFLATED_VERB_REPLACEMENTS.put("orchestrated", "implemented");
        INFLATED_VERB_REPLACEMENTS.put("Directed", "Implemented");
        INFLATED_VERB_REPLACEMENTS.put("directed", "implemented");
        INFLATED_VERB_REPLACEMENTS.put("Supervised", "Coordinated");
        INFLATED_VERB_REPLACEMENTS.put("supervised", "coordinated");
        INFLATED_VERB_REPLACEMENTS.put("Founded", "Built");
        INFLATED_VERB_REPLACEMENTS.put("founded", "built");
        INFLATED_VERB_REPLACEMENTS.put("Pioneered", "Developed");
        INFLATED_VERB_REPLACEMENTS.put("pioneered", "developed");
        INFLATED_VERB_REPLACEMENTS.put("Oversaw", "Managed");
        INFLATED_VERB_REPLACEMENTS.put("oversaw", "managed");
        INFLATED_VERB_REPLACEMENTS.put("Governed", "Maintained");
        INFLATED_VERB_REPLACEMENTS.put("governed", "maintained");
    }

    // Pattern to detect invented domain business impact not supported by the original technical statement
    private static final Pattern INVENTED_BUSINESS_IMPACT_PATTERN = Pattern.compile(
            "(?i)\\b(?:improving|enhancing|optimizing|boosting|increasing|maximizing)\\s+(?:transaction\\s+handling\\s+efficiency|quarterly\\s+revenue|sales\\s+conversion|customer\\s+retention|profit\\s+margins?|checkout\\s+conversion|business\\s+revenue)\\b"
    );

    public record EvidenceValidationResult(
            boolean valid,
            String sanitizedText,
            String evidenceStatus, // PRESERVED, NEEDS_USER_METRICS, UNSUPPORTED_REJECTED
            List<String> violations,
            String rejectionReason
    ) {}

    /**
     * Checks if a cited quote or skill appears directly in the resume text.
     */
    public boolean verifyDirectEvidence(String snippet, String rawResumeText) {
        if (snippet == null || snippet.isBlank() || rawResumeText == null || rawResumeText.isBlank()) {
            return false;
        }

        String normSnippet = normalize(snippet);
        String normResume = normalize(rawResumeText);

        if (normResume.contains(normSnippet)) {
            return true;
        }

        String[] words = normSnippet.split("\\s+");
        if (words.length <= 1) {
            return normResume.contains(normSnippet);
        }

        int matches = 0;
        for (String w : words) {
            if (w.length() > 2 && normResume.contains(w)) {
                matches++;
            }
        }
        return ((double) matches / words.length) >= 0.70;
    }

    /**
     * Inspects a suggested rewrite compared to the original text.
     * Validates against invented project names, responsibility inflation,
     * fabricated metrics, and hallucinated business impact.
     * Sanitizes recoverable claims or flags as UNSUPPORTED_REJECTED.
     */
    public EvidenceValidationResult validateAndSanitize(String originalText, String suggestedText) {
        if (originalText == null || originalText.isBlank()) {
            return new EvidenceValidationResult(false, suggestedText, "UNSUPPORTED_REJECTED",
                    List.of("Original text is empty"), "Original statement is empty");
        }
        if (suggestedText == null || suggestedText.isBlank()) {
            return new EvidenceValidationResult(false, "", "UNSUPPORTED_REJECTED",
                    List.of("Suggested text is empty"), "Suggested rewrite is empty");
        }

        List<String> violations = new ArrayList<>();
        String sanitized = suggestedText.trim();
        String origNorm = originalText.toLowerCase();

        // 1. Technology / Keyword Relevance Check (Prevent complete domain hallucinations)
        Set<String> origWords = extractSubstantiveWords(originalText);
        Set<String> suggWords = extractSubstantiveWords(suggestedText);

        int overlapCount = 0;
        for (String sw : suggWords) {
            boolean matched = false;
            if (origWords.contains(sw) || origNorm.contains(sw)) {
                matched = true;
            } else {
                for (String ow : origWords) {
                    if (sw.startsWith(ow) || ow.startsWith(sw) ||
                       (sw.length() >= 4 && ow.length() >= 4 && (sw.contains(ow) || ow.contains(sw)))) {
                        matched = true;
                        break;
                    }
                }
            }
            if (matched) {
                overlapCount++;
            }
        }

        // If suggestion has zero substantive overlap with original technical statement, reject as hallucination
        if (!origWords.isEmpty() && overlapCount == 0) {
            violations.add("Complete domain disconnect: Suggestion introduces technologies and concepts not in original text.");
            return new EvidenceValidationResult(false, suggestedText, "UNSUPPORTED_REJECTED",
                    violations, "Suggestion has no substantive relationship to original experience.");
        }

        // 2. Responsibility / Role Inflation Check (e.g. Developed -> Architected)
        boolean originalHadLeadership = containsLeadershipKeywords(originalText);
        if (!originalHadLeadership) {
            for (Map.Entry<String, String> entry : INFLATED_VERB_REPLACEMENTS.entrySet()) {
                String inflatedVerb = entry.getKey();
                String safeReplacement = entry.getValue();

                // Match as standalone word
                Pattern verbPattern = Pattern.compile("\\b" + Pattern.quote(inflatedVerb) + "\\b");
                if (verbPattern.matcher(sanitized).find()) {
                    violations.add(String.format("Inflated responsibility: Promoted non-leadership action to '%s' without evidence.", inflatedVerb));
                    sanitized = verbPattern.matcher(sanitized).replaceAll(safeReplacement);
                }
            }
        }

        // 3. Invented Project Name / Named Entity Check
        Matcher projectMatcher = INVENTED_PROJECT_PHRASE_PATTERN.matcher(sanitized);
        StringBuffer projectBuffer = new StringBuffer();
        while (projectMatcher.find()) {
            String fullClause = projectMatcher.group(0);
            String projectName = projectMatcher.group(1);

            if (!origNorm.contains(projectName.toLowerCase())) {
                violations.add(String.format("Invented project name: '%s' not present in original statement.", projectName));
                // Remove the unevidenced project phrase (e.g., "for a Corporate Recruitment System ")
                projectMatcher.appendReplacement(projectBuffer, "");
            } else {
                projectMatcher.appendReplacement(projectBuffer, Matcher.quoteReplacement(fullClause));
            }
        }
        projectMatcher.appendTail(projectBuffer);
        sanitized = cleanUpExtraSpaces(projectBuffer.toString());

        // 4. Invented Business Impact Check
        Matcher impactMatcher = INVENTED_BUSINESS_IMPACT_PATTERN.matcher(sanitized);
        StringBuffer impactBuffer = new StringBuffer();
        while (impactMatcher.find()) {
            String impactClause = impactMatcher.group(0);
            String impactLower = impactClause.toLowerCase();

            // Check if domain terms are in original text
            boolean domainPresent = false;
            for (String domainTerm : List.of("transaction", "revenue", "sales", "retention", "profit", "conversion", "churn")) {
                if (impactLower.contains(domainTerm) && origNorm.contains(domainTerm)) {
                    domainPresent = true;
                    break;
                }
            }

            if (!domainPresent) {
                violations.add(String.format("Invented business impact claim: '%s' not established in original experience.", impactClause));
                // Sanitize to general technical execution phrasing
                impactMatcher.appendReplacement(impactBuffer, "improving application performance and execution efficiency");
            } else {
                impactMatcher.appendReplacement(impactBuffer, Matcher.quoteReplacement(impactClause));
            }
        }
        impactMatcher.appendTail(impactBuffer);
        sanitized = cleanUpExtraSpaces(impactBuffer.toString());

        // 5. Invented Hardcoded Metrics / Percentages / Financial Figures Check
        Set<String> originalMetrics = extractMetrics(originalText);
        Set<String> suggestedMetricsOutsidePlaceholders = extractMetricsOutsidePlaceholders(sanitized);

        boolean hasInventedHardcodedMetrics = false;
        for (String sm : suggestedMetricsOutsidePlaceholders) {
            if (!originalMetrics.contains(sm.toLowerCase())) {
                hasInventedHardcodedMetrics = true;
                violations.add(String.format("Invented unevidenced metric: '%s' not present in original text.", sm));
                // Replace invented hardcoded metric with safe metric placeholder
                String placeholder = sm.contains("%")
                        ? "[insert %, e.g., " + sm + "]"
                        : (sm.contains("$") ? "[insert financial figure, e.g., " + sm + "]" : "[insert quantifiable metric, e.g., " + sm + "]");
                sanitized = sanitized.replace(sm, placeholder);
            }
        }

        // Determine final evidence status
        String evidenceStatus;
        if (hasInventedHardcodedMetrics) {
            evidenceStatus = "NEEDS_USER_METRICS";
        } else {
            evidenceStatus = "PRESERVED";
        }

        if (violations.isEmpty()) {
            log.debug("Suggested text verified with 100% evidence preservation.");
        } else {
            log.info("Sanitized {} unsupported claims in suggestion: {}", violations.size(), String.join("; ", violations));
        }

        return new EvidenceValidationResult(true, sanitized, evidenceStatus, violations, null);
    }

    /**
     * Backward-compatible evaluation returning PRESERVED, NEEDS_USER_METRICS, or UNSUPPORTED_REJECTED.
     */
    public String evaluateEvidenceStatus(String originalText, String suggestedText) {
        EvidenceValidationResult result = validateAndSanitize(originalText, suggestedText);
        return result.evidenceStatus();
    }

    /**
     * Sanitize and format placeholders so the user clearly knows where to insert their own verified metrics.
     */
    public String sanitizePlaceholders(String text) {
        if (text == null) return "";
        return text.trim();
    }

    private boolean containsLeadershipKeywords(String text) {
        String lower = text.toLowerCase();
        for (String k : List.of("architect", "lead", "spearheaded", "directed", "supervised", "founded", "pioneered", "orchestrated", "head of", "director")) {
            if (lower.contains(k)) return true;
        }
        return false;
    }

    private Set<String> extractMetrics(String text) {
        Set<String> metrics = new HashSet<>();
        if (text == null) return metrics;
        Matcher matcher = NUMERIC_METRIC_PATTERN.matcher(text);
        while (matcher.find()) {
            metrics.add(matcher.group().toLowerCase().trim());
        }
        return metrics;
    }

    private Set<String> extractMetricsOutsidePlaceholders(String text) {
        Set<String> metrics = new HashSet<>();
        if (text == null) return metrics;

        // Mask placeholders first so "[insert %, e.g., 30%]" does not get flagged as hardcoded
        String masked = PLACEHOLDER_PATTERN.matcher(text).replaceAll(" ");

        Matcher matcher = NUMERIC_METRIC_PATTERN.matcher(masked);
        while (matcher.find()) {
            metrics.add(matcher.group().toLowerCase().trim());
        }
        return metrics;
    }

    private Set<String> extractSubstantiveWords(String text) {
        Set<String> words = new HashSet<>();
        if (text == null) return words;

        String norm = normalize(text);
        for (String w : norm.split("\\s+")) {
            if (w.length() > 3 && !STOP_WORDS.contains(w)) {
                words.add(w);
            }
        }
        return words;
    }

    private String cleanUpExtraSpaces(String text) {
        return text.replaceAll("\\s{2,}", " ")
                   .replaceAll("\\s+,", ",")
                   .replaceAll("\\s+\\.", ".")
                   .replaceAll("using\\s+,", "using")
                   .replaceAll("using\\s+and\\s+", "using ")
                   .trim();
    }

    private String normalize(String str) {
        return str.toLowerCase()
                  .replaceAll("[^a-z0-9\\s]", " ")
                  .replaceAll("\\s+", " ")
                  .trim();
    }

    private static final Set<String> STOP_WORDS = Set.of(
            "that", "this", "with", "from", "using", "into", "over", "were", "been",
            "have", "will", "would", "could", "should", "some", "more", "most", "also",
            "such", "than", "then", "very", "about", "after", "before", "between"
    );
}

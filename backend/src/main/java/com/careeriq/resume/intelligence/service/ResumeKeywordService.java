package com.careeriq.resume.intelligence.service;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ResumeKeywordService {

    public static final Map<String, List<String>> ROLE_KEYWORD_TAXONOMY = Map.of(
            "BACKEND", List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs", "Microservices", "Docker", "Kubernetes", "Kafka", "Redis", "Hibernate", "CI/CD", "AWS", "SQL", "Unit Testing", "Git"),
            "FRONTEND", List.of("Angular", "TypeScript", "JavaScript", "HTML5", "CSS3", "RxJS", "Responsive Design", "REST APIs", "Git", "Webpack", "TailwindCSS", "State Management"),
            "FULLSTACK", List.of("Java", "Spring Boot", "Angular", "TypeScript", "PostgreSQL", "REST APIs", "Docker", "Git", "Microservices", "HTML5", "CSS3", "CI/CD", "AWS"),
            "DEVOPS", List.of("Docker", "Kubernetes", "AWS", "Terraform", "CI/CD", "Linux", "Git", "Prometheus", "Grafana", "Ansible", "Bash", "Python", "Cloud Security"),
            "DATA", List.of("Python", "SQL", "PostgreSQL", "Spark", "Kafka", "Data Modeling", "ETL", "Airflow", "Pandas", "AWS", "Tableau", "Git")
    );

    public record KeywordAnalysisResult(
            List<String> matchedKeywords,
            List<String> missingKeywords,
            int keywordScore,
            Map<String, Integer> keywordDensity
    ) {}

    public KeywordAnalysisResult analyzeKeywords(String resumeText, String targetRole, String jobDescription) {
        String lowerResume = (resumeText != null ? resumeText : "").toLowerCase();
        List<String> targetTaxonomy = resolveTaxonomyForRole(targetRole);

        Set<String> expectedKeywords = new LinkedHashSet<>(targetTaxonomy);

        // If a specific job description is provided, extract additional relevant keywords
        if (jobDescription != null && !jobDescription.isBlank()) {
            expectedKeywords.addAll(extractKeywordsFromJd(jobDescription));
        }

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        Map<String, Integer> density = new HashMap<>();

        for (String kw : expectedKeywords) {
            int count = countOccurrences(lowerResume, kw.toLowerCase());
            if (count > 0) {
                matched.add(kw);
                density.put(kw, count);
            } else {
                missing.add(kw);
            }
        }

        int score = expectedKeywords.isEmpty() ? 70 :
                (int) Math.round(((double) matched.size() / expectedKeywords.size()) * 100.0);
        score = Math.min(100, Math.max(20, score));

        return new KeywordAnalysisResult(matched, missing, score, density);
    }

    private List<String> resolveTaxonomyForRole(String targetRole) {
        if (targetRole == null || targetRole.isBlank()) {
            return ROLE_KEYWORD_TAXONOMY.get("BACKEND");
        }
        String lower = targetRole.toLowerCase();
        if (lower.contains("front") || lower.contains("ui") || lower.contains("web")) {
            return ROLE_KEYWORD_TAXONOMY.get("FRONTEND");
        }
        if (lower.contains("full") || lower.contains("staff") || lower.contains("lead")) {
            return ROLE_KEYWORD_TAXONOMY.get("FULLSTACK");
        }
        if (lower.contains("devops") || lower.contains("cloud") || lower.contains("infra") || lower.contains("sre")) {
            return ROLE_KEYWORD_TAXONOMY.get("DEVOPS");
        }
        if (lower.contains("data") || lower.contains("analytics") || lower.contains("ml") || lower.contains("ai")) {
            return ROLE_KEYWORD_TAXONOMY.get("DATA");
        }
        return ROLE_KEYWORD_TAXONOMY.get("BACKEND");
    }

    private Set<String> extractKeywordsFromJd(String jd) {
        Set<String> extracted = new LinkedHashSet<>();
        List<String> allTech = List.of(
                "Java", "Spring Boot", "PostgreSQL", "SQL", "Hibernate", "REST APIs", "Microservices",
                "Docker", "Kubernetes", "Kafka", "Redis", "AWS", "GCP", "Azure", "Linux", "Git",
                "Angular", "TypeScript", "React", "Node.js", "Python", "Go", "CI/CD", "JUnit",
                "Distributed Systems", "System Design", "Agile", "Scrum", "TDD", "GraphQL", "NoSQL"
        );
        String lowerJd = jd.toLowerCase();
        for (String tech : allTech) {
            if (lowerJd.contains(tech.toLowerCase())) {
                extracted.add(tech);
            }
        }
        return extracted;
    }

    private int countOccurrences(String text, String keyword) {
        if (keyword.length() <= 2) {
            // Whole word match for short keywords like Go, C, R, AI
            Pattern p = Pattern.compile("\\b" + Pattern.quote(keyword) + "\\b", Pattern.CASE_INSENSITIVE);
            Matcher m = p.matcher(text);
            int count = 0;
            while (m.find()) count++;
            return count;
        }

        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(keyword, idx)) != -1) {
            count++;
            idx += keyword.length();
        }
        return count;
    }
}

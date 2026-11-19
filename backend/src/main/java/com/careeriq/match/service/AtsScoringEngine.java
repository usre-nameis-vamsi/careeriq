package com.careeriq.match.service;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class AtsScoringEngine {

    private static final List<String> TECH_DICTIONARY = List.of(
        "Java", "Java 21", "Java 17", "Spring Boot", "Spring Boot 3", "Spring Data JPA",
        "Spring Security", "Hibernate", "JPA", "PostgreSQL", "SQL", "REST", "REST APIs",
        "Microservices", "Docker", "Kubernetes", "Kafka", "Redis", "AWS", "Cloud",
        "CI/CD", "Angular", "TypeScript", "JavaScript", "HTML5", "CSS3", "Git",
        "Maven", "Gradle", "JUnit", "Unit Testing", "Distributed Systems", "System Design",
        "Flyway", "Liquibase", "Linux", "Reactive Programming", "NoSQL", "GraphQL"
    );

    public record AnalysisResult(
        int overallScore,
        int technicalScore,
        int keywordScore,
        int experienceScore,
        List<String> matchedSkills,
        List<String> missingSkills,
        List<String> missingKeywords,
        List<String> strengths,
        List<String> weaknesses,
        List<String> recommendations,
        List<String> suggestedBullets
    ) {}

    public AnalysisResult analyze(String jobDescription, String resumeContent) {
        String jdLower = (jobDescription != null ? jobDescription : "").toLowerCase();
        String resumeLower = (resumeContent != null ? resumeContent : "").toLowerCase();

        // 1. Identify skills mentioned in Job Description
        List<String> jdSkills = TECH_DICTIONARY.stream()
            .filter(skill -> jdLower.contains(skill.toLowerCase()))
            .distinct()
            .collect(Collectors.toList());

        if (jdSkills.isEmpty()) {
            jdSkills = List.of("Java", "Spring Boot", "PostgreSQL", "REST APIs", "Git");
        }

        // 2. Identify matched vs missing skills
        List<String> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();

        for (String skill : jdSkills) {
            String baseSkill = skill.replaceAll("\\s+\\d+(\\.\\d+)*$", "");
            if (resumeLower.contains(skill.toLowerCase()) || resumeLower.contains(baseSkill.toLowerCase())) {
                matchedSkills.add(skill);
            } else {
                missingSkills.add(skill);
            }
        }

        // 3. Technical Match Percentage
        int technicalScore = jdSkills.isEmpty() ? 75 :
            (int) Math.round(((double) matchedSkills.size() / jdSkills.size()) * 100.0);

        // 4. Keyword Coverage
        List<String> missingKeywords = new ArrayList<>();
        int keywordCount = 0;
        int keywordMatched = 0;

        List<String> standardKeywords = List.of(
            "scalability", "performance", "optimization", "architecture", "security",
            "agile", "collaboration", "integration", "deployment", "testing"
        );

        for (String kw : standardKeywords) {
            if (jdLower.contains(kw)) {
                keywordCount++;
                if (resumeLower.contains(kw)) {
                    keywordMatched++;
                } else {
                    missingKeywords.add(capitalize(kw));
                }
            }
        }

        int keywordScore = keywordCount == 0 ? 80 :
            (int) Math.round(((double) keywordMatched / keywordCount) * 100.0);

        // 5. Experience Relevance
        int experienceYears = extractYears(resumeLower);
        int experienceScore = experienceYears >= 5 ? 95 : (experienceYears >= 3 ? 85 : (experienceYears >= 1 ? 75 : 65));

        // 6. Overall Weighted Score (0 - 100)
        int overallScore = (int) Math.round(
            (technicalScore * 0.45) + (keywordScore * 0.30) + (experienceScore * 0.25)
        );
        overallScore = Math.min(99, Math.max(30, overallScore));

        // 7. Contextual Strengths
        List<String> strengths = new ArrayList<>();
        if (!matchedSkills.isEmpty()) {
            strengths.add("Direct alignment on core technical capabilities: " + String.join(", ", matchedSkills.stream().limit(4).toList()) + ".");
        }
        if (experienceYears >= 3) {
            strengths.add("Demonstrated professional background with ~" + experienceYears + " years of industry experience.");
        }
        strengths.add("Well-structured technical narrative with relevant engineering terminology.");

        // 8. Weaknesses / Gaps
        List<String> weaknesses = new ArrayList<>();
        if (!missingSkills.isEmpty()) {
            weaknesses.add("Missing target technical proficiencies required by posting: " + String.join(", ", missingSkills.stream().limit(4).toList()) + ".");
        }
        if (!missingKeywords.isEmpty()) {
            weaknesses.add("Underrepresented operational keywords: " + String.join(", ", missingKeywords) + ".");
        }

        // 9. Recommendations
        List<String> recommendations = new ArrayList<>();
        if (!missingSkills.isEmpty()) {
            recommendations.add("Explicitly incorporate " + missingSkills.get(0) + " into your project summaries or skills list.");
        }
        recommendations.add("Quantify your project outcomes using metrics (e.g., 'reduced API response time by 30%').");
        recommendations.add("Ensure section headers match standard ATS taxonomies (Experience, Education, Skills).");

        // 10. Suggested High-Impact Bullet Points
        List<String> suggestedBullets = new ArrayList<>();
        if (matchedSkills.contains("Spring Boot") || matchedSkills.contains("Java")) {
            suggestedBullets.add("Architected high-throughput Spring Boot REST microservices with PostgreSQL persistence, reducing endpoint latency by 25%.");
        }
        if (!missingSkills.isEmpty()) {
            suggestedBullets.add("Engineered automated CI/CD and deployment workflows using " + missingSkills.get(0) + ", accelerating delivery release cycles.");
        } else {
            suggestedBullets.add("Implemented distributed caching and query optimization strategies across PostgreSQL databases, increasing throughput by 40%.");
        }

        return new AnalysisResult(
            overallScore,
            technicalScore,
            keywordScore,
            experienceScore,
            matchedSkills,
            missingSkills,
            missingKeywords,
            strengths,
            weaknesses,
            recommendations,
            suggestedBullets
        );
    }

    private int extractYears(String text) {
        Pattern pattern = Pattern.compile("(\\d+)\\+?\\s*(?:years|yrs)", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(text);
        int max = 0;
        while (matcher.find()) {
            try {
                int y = Integer.parseInt(matcher.group(1));
                if (y > max && y < 40) max = y;
            } catch (NumberFormatException ignored) {}
        }
        return max > 0 ? max : 3;
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return "";
        return Character.toUpperCase(str.charAt(0)) + str.substring(1);
    }
}

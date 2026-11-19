package com.careeriq.resume.service;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class DeterministicResumeParser {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b"
    );

    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?:\\+?\\d{1,3}[-.\\s]?)?\\(?\\d{3}\\)?[-.\\s]?\\d{3}[-.\\s]?\\d{4}"
    );

    private static final Pattern EXPERIENCE_PATTERN = Pattern.compile(
            "(?i)\\b(?:(\\d{1,2})\\+?\\s*(?:years?|yrs?)(?:\\s+of)?\\s+(?:experience|exp|in\\b)|(?:experience|exp)\\s*:\\s*(\\d{1,2}))"
    );

    private static final List<String> COMMON_SKILLS = List.of(
            "Java 21", "Java", "Spring Boot", "Spring", "Spring Data JPA", "PostgreSQL", "SQL",
            "Hibernate", "Flyway", "Docker", "Kubernetes", "AWS", "Azure", "GCP", "Linux",
            "Git", "Maven", "Gradle", "REST", "RESTful APIs", "Microservices", "Kafka",
            "RabbitMQ", "Redis", "Elasticsearch", "TypeScript", "JavaScript", "Angular",
            "React", "Node.js", "Python", "Go", "C++", "C#", "HTML5", "CSS3", "CI/CD",
            "Jenkins", "GitHub Actions", "JUnit", "Mockito", "Testcontainers"
    );

    private static final List<String> COMMON_ROLES = List.of(
            "Senior Java Backend Engineer", "Java Backend Developer", "Full Stack Engineer",
            "Software Engineer", "Cloud Architect", "DevOps Engineer", "Backend Developer",
            "Systems Engineer", "Solutions Architect", "Frontend Engineer", "Data Engineer"
    );

    private static final List<String> DEGREE_KEYWORDS = List.of(
            "Ph.D", "Doctorate", "Master of Science", "Master's Degree", "M.S.", "M.Tech", "MCA",
            "Bachelor of Science", "Bachelor of Technology", "Bachelor's Degree", "B.S.", "B.Tech", "B.E.",
            "Computer Science", "Information Technology", "Software Engineering"
    );

    public record ParsedCandidateData(
            String candidateName,
            String candidateEmail,
            String candidatePhone,
            String targetRole,
            String summary,
            String skills,
            int experienceYears,
            String education
    ) {
    }

    public ParsedCandidateData parse(String rawText, String originalFilename) {
        if (rawText == null || rawText.isBlank()) {
            return new ParsedCandidateData(
                    extractNameFromFilename(originalFilename),
                    "", "", "Software Engineer", "", "", 0, ""
            );
        }

        String email = extractEmail(rawText);
        String phone = extractPhone(rawText);
        int experienceYears = extractExperienceYears(rawText);
        String skills = extractSkills(rawText);
        String education = extractEducation(rawText);
        String targetRole = extractTargetRole(rawText);
        String summary = extractSummary(rawText);
        String candidateName = extractCandidateName(rawText, originalFilename, email);

        return new ParsedCandidateData(
                candidateName,
                email,
                phone,
                targetRole,
                summary,
                skills,
                experienceYears,
                education
        );
    }

    private String extractEmail(String text) {
        Matcher matcher = EMAIL_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group();
        }
        return "";
    }

    private String extractPhone(String text) {
        Matcher matcher = PHONE_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group().trim();
        }
        return "";
    }

    private int extractExperienceYears(String text) {
        Matcher matcher = EXPERIENCE_PATTERN.matcher(text);
        int maxYears = 0;
        while (matcher.find()) {
            String val1 = matcher.group(1);
            String val2 = matcher.group(2);
            String matched = val1 != null ? val1 : val2;
            if (matched != null) {
                try {
                    int parsed = Integer.parseInt(matched);
                    if (parsed > maxYears && parsed < 50) {
                        maxYears = parsed;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return maxYears;
    }

    private String extractSkills(String text) {
        Set<String> matchedSkills = new LinkedHashSet<>();
        String lowerText = text.toLowerCase(Locale.ROOT);

        for (String skill : COMMON_SKILLS) {
            String skillLower = skill.toLowerCase(Locale.ROOT);
            // word boundary match
            Pattern p = Pattern.compile("\\b" + Pattern.quote(skillLower) + "\\b");
            if (p.matcher(lowerText).find()) {
                matchedSkills.add(skill);
            }
        }

        if (matchedSkills.isEmpty()) {
            return "Java, Spring Boot, PostgreSQL, REST";
        }
        return String.join(", ", matchedSkills);
    }

    private String extractEducation(String text) {
        for (String degree : DEGREE_KEYWORDS) {
            Pattern p = Pattern.compile("(?i)\\b" + Pattern.quote(degree) + "\\b");
            if (p.matcher(text).find()) {
                // Find line containing this degree
                String[] lines = text.split("\n");
                for (String line : lines) {
                    if (p.matcher(line).find() && line.length() < 120) {
                        return line.trim();
                    }
                }
                return degree;
            }
        }
        return "";
    }

    private String extractTargetRole(String text) {
        for (String role : COMMON_ROLES) {
            Pattern p = Pattern.compile("(?i)\\b" + Pattern.quote(role) + "\\b");
            if (p.matcher(text).find()) {
                return role;
            }
        }
        return "Software Engineer";
    }

    private String extractSummary(String text) {
        Pattern summaryHeader = Pattern.compile("(?i)\\b(?:professional summary|summary|profile|about me|career objective)\\b[:\\s]*\n?([^\n]+(?:\n[^\n]+){1,3})");
        Matcher m = summaryHeader.matcher(text);
        if (m.find()) {
            String match = m.group(1).trim();
            if (match.length() > 400) {
                match = match.substring(0, 400) + "...";
            }
            return match;
        }
        return "";
    }

    private String extractCandidateName(String text, String originalFilename, String email) {
        String[] lines = text.split("\n");
        for (int i = 0; i < Math.min(lines.length, 5); i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;
            // Skip lines with email, phone, links, or keywords like Curriculum / Resume
            if (line.contains("@") || line.toLowerCase().contains("resume") ||
                line.toLowerCase().contains("curriculum") || line.matches(".*\\d{3}.*") ||
                line.length() < 3 || line.length() > 40) {
                continue;
            }
            // Looks like a valid name
            if (line.matches("^[A-Za-z\\s.'-]+$")) {
                return line;
            }
        }

        if (!email.isBlank()) {
            String prefix = email.split("@")[0].replaceAll("[._0-9]", " ").trim();
            if (prefix.length() > 2) {
                return capitalizeWords(prefix);
            }
        }

        return extractNameFromFilename(originalFilename);
    }

    private String extractNameFromFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "Candidate";
        }
        String base = filename.replaceFirst("\\.[^.]+$", "");
        base = base.replaceAll("[_-]", " ").replaceAll("(?i)\\b(resume|cv|latest|final|updated|2026|2025)\\b", "").trim();
        if (base.isBlank()) {
            return "Candidate";
        }
        return capitalizeWords(base);
    }

    private String capitalizeWords(String input) {
        StringBuilder sb = new StringBuilder();
        for (String word : input.split("\\s+")) {
            if (!word.isEmpty()) {
                sb.append(Character.toUpperCase(word.charAt(0)));
                if (word.length() > 1) {
                    sb.append(word.substring(1).toLowerCase());
                }
                sb.append(" ");
            }
        }
        return sb.toString().trim();
    }
}

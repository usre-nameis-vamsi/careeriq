package com.careeriq.job.intelligence;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

@Service
public class JobSkillTaxonomyService {

    public record TaxonomyCategory(String categoryName, List<String> canonicalSkills) {}

    private final Map<String, String> synonymToCanonical = new HashMap<>();
    private final List<TaxonomyCategory> categories = new ArrayList<>();

    public JobSkillTaxonomyService() {
        initializeTaxonomy();
    }

    private void initializeTaxonomy() {
        // 1. Languages
        List<String> languages = List.of(
                "Java", "Python", "TypeScript", "JavaScript", "Go", "C++", "C#",
                "Ruby", "PHP", "Rust", "Swift", "Kotlin", "Scala", "SQL", "HTML5", "CSS3"
        );
        categories.add(new TaxonomyCategory("Languages", languages));

        // 2. Frameworks & Libraries
        List<String> frameworks = List.of(
                "Spring Boot", "Angular", "React", "Vue.js", "Node.js", "Express",
                "Django", "FastAPI", "Flask", ".NET Core", "Next.js", "Spring Web", "Hibernate"
        );
        categories.add(new TaxonomyCategory("Frameworks", frameworks));

        // 3. Databases & Caching
        List<String> databases = List.of(
                "PostgreSQL", "MySQL", "MongoDB", "Redis", "Oracle", "Microsoft SQL Server",
                "Cassandra", "DynamoDB", "Elasticsearch", "SQLite"
        );
        categories.add(new TaxonomyCategory("Databases", databases));

        // 4. Cloud & DevOps
        List<String> cloudDevops = List.of(
                "AWS", "Microsoft Azure", "Google Cloud Platform", "Docker", "Kubernetes",
                "Terraform", "CI/CD", "Jenkins", "GitHub Actions", "Linux", "Ansible", "Helm"
        );
        categories.add(new TaxonomyCategory("Cloud & DevOps", cloudDevops));

        // 5. AI & Machine Learning
        List<String> aiMl = List.of(
                "Generative AI", "PyTorch", "TensorFlow", "Large Language Models",
                "Prompt Engineering", "LangChain", "Computer Vision", "NLP", "Machine Learning"
        );
        categories.add(new TaxonomyCategory("AI & Machine Learning", aiMl));

        // 6. Architecture & Practices
        List<String> architecture = List.of(
                "Microservices", "REST APIs", "GraphQL", "Apache Kafka", "RabbitMQ",
                "Event-Driven Architecture", "System Design", "Agile", "Scrum", "TDD"
        );
        categories.add(new TaxonomyCategory("Architecture & Practices", architecture));

        // Synonyms mapping
        synonymToCanonical.put("postgres", "PostgreSQL");
        synonymToCanonical.put("postgresql", "PostgreSQL");
        synonymToCanonical.put("reactjs", "React");
        synonymToCanonical.put("react.js", "React");
        synonymToCanonical.put("angularjs", "Angular");
        synonymToCanonical.put("k8s", "Kubernetes");
        synonymToCanonical.put("amazon web services", "AWS");
        synonymToCanonical.put("gcp", "Google Cloud Platform");
        synonymToCanonical.put("google cloud", "Google Cloud Platform");
        synonymToCanonical.put("azure", "Microsoft Azure");
        synonymToCanonical.put("dotnet", ".NET Core");
        synonymToCanonical.put(".net", ".NET Core");
        synonymToCanonical.put("spring", "Spring Boot");
        synonymToCanonical.put("springboot", "Spring Boot");
        synonymToCanonical.put("ts", "TypeScript");
        synonymToCanonical.put("js", "JavaScript");
        synonymToCanonical.put("golang", "Go");
        synonymToCanonical.put("rest", "REST APIs");
        synonymToCanonical.put("restful", "REST APIs");
        synonymToCanonical.put("kafka", "Apache Kafka");
        synonymToCanonical.put("genai", "Generative AI");
        synonymToCanonical.put("llm", "Large Language Models");
        synonymToCanonical.put("llms", "Large Language Models");
    }

    public String canonicalize(String skill) {
        if (skill == null || skill.isBlank()) return "";
        String trimmed = skill.trim();
        String lower = trimmed.toLowerCase();
        return synonymToCanonical.getOrDefault(lower, trimmed);
    }

    public List<TaxonomyCategory> getCategories() {
        return categories;
    }

    /**
     * Extracts known canonical skills present in arbitrary job description or resume text.
     */
    public List<String> extractKnownSkills(String text) {
        if (text == null || text.isBlank()) return List.of();
        Set<String> detected = new LinkedHashSet<>();
        String lower = text.toLowerCase();

        for (TaxonomyCategory cat : categories) {
            for (String skill : cat.canonicalSkills()) {
                Pattern pattern = Pattern.compile("\\b" + Pattern.quote(skill.toLowerCase()) + "\\b");
                if (pattern.matcher(lower).find()) {
                    detected.add(skill);
                }
            }
        }

        // Also check synonyms
        for (Map.Entry<String, String> entry : synonymToCanonical.entrySet()) {
            Pattern pattern = Pattern.compile("\\b" + Pattern.quote(entry.getKey()) + "\\b");
            if (pattern.matcher(lower).find()) {
                detected.add(entry.getValue());
            }
        }

        return new ArrayList<>(detected);
    }
}

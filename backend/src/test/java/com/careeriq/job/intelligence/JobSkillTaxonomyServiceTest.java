package com.careeriq.job.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobSkillTaxonomyServiceTest {

    private final JobSkillTaxonomyService taxonomyService = new JobSkillTaxonomyService();

    @Test
    @DisplayName("canonicalize should map synonyms to standardized canonical skills")
    void canonicalize_normalizesSynonyms() {
        assertThat(taxonomyService.canonicalize("postgres")).isEqualTo("PostgreSQL");
        assertThat(taxonomyService.canonicalize("reactjs")).isEqualTo("React");
        assertThat(taxonomyService.canonicalize("k8s")).isEqualTo("Kubernetes");
        assertThat(taxonomyService.canonicalize("springboot")).isEqualTo("Spring Boot");
        assertThat(taxonomyService.canonicalize("golang")).isEqualTo("Go");
    }

    @Test
    @DisplayName("extractKnownSkills should extract canonical skills from arbitrary technical text")
    void extractKnownSkills_extractsFromText() {
        String jd = "Looking for a backend engineer proficient in Java, Spring Boot, Postgres, Docker, and Kubernetes microservices.";
        List<String> skills = taxonomyService.extractKnownSkills(jd);

        assertThat(skills).contains("Java", "Spring Boot", "PostgreSQL", "Docker", "Kubernetes", "Microservices");
    }
}

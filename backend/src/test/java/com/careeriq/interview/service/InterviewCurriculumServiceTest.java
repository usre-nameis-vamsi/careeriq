package com.careeriq.interview.service;

import com.careeriq.interview.dto.LearningContentDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InterviewCurriculumServiceTest {

    private InterviewCurriculumService curriculumService;

    @BeforeEach
    void setUp() {
        curriculumService = new InterviewCurriculumService();
    }

    @Test
    @DisplayName("Should contain all 7 core categories")
    void testAllCategoriesPresent() {
        List<String> categories = curriculumService.getCategories();
        assertEquals(7, categories.size());
        assertTrue(categories.contains("Angular"));
        assertTrue(categories.contains("Data Structures and Algorithms"));
        assertTrue(categories.contains("Java 21"));
        assertTrue(categories.contains("PostgreSQL"));
        assertTrue(categories.contains("Spring Boot"));
        assertTrue(categories.contains("Spring Security"));
        assertTrue(categories.contains("System Design"));
    }

    @Test
    @DisplayName("Should return distinct subsections for Entry, Mid, and Senior levels across all categories")
    void testDistinctSubsectionsByDifficulty() {
        for (String cat : curriculumService.getCategories()) {
            List<InterviewCurriculumService.SubsectionDef> entry =
                    curriculumService.getSubsectionsForCategoryAndDifficulty(cat, "Entry");
            List<InterviewCurriculumService.SubsectionDef> mid =
                    curriculumService.getSubsectionsForCategoryAndDifficulty(cat, "Mid");
            List<InterviewCurriculumService.SubsectionDef> senior =
                    curriculumService.getSubsectionsForCategoryAndDifficulty(cat, "Senior");

            assertFalse(entry.isEmpty(), "Entry subsections should not be empty for " + cat);
            assertFalse(mid.isEmpty(), "Mid subsections should not be empty for " + cat);
            assertFalse(senior.isEmpty(), "Senior subsections should not be empty for " + cat);

            // Confirm titles are not identical
            assertNotEquals(entry.get(0).title(), mid.get(0).title(), "Entry and Mid should have different first topics in " + cat);
            assertNotEquals(mid.get(0).title(), senior.get(0).title(), "Mid and Senior should have different first topics in " + cat);

            // Confirm IDs are unique
            long uniqueIds = List.of(entry, mid, senior).stream()
                    .flatMap(List::stream)
                    .map(InterviewCurriculumService.SubsectionDef::id)
                    .distinct()
                    .count();
            assertEquals(entry.size() + mid.size() + senior.size(), uniqueIds, "All subsection IDs must be unique for " + cat);
        }
    }

    @Test
    @DisplayName("Should verify total subsection counts match the 225 curriculum matrix")
    void testCurriculumCounts() {
        assertEquals(10, curriculumService.getSubsectionsForCategoryAndDifficulty("Angular", "Entry").size());
        assertEquals(12, curriculumService.getSubsectionsForCategoryAndDifficulty("Angular", "Mid").size());
        assertEquals(11, curriculumService.getSubsectionsForCategoryAndDifficulty("Angular", "Senior").size());

        assertEquals(10, curriculumService.getSubsectionsForCategoryAndDifficulty("Java 21", "Entry").size());
        assertEquals(12, curriculumService.getSubsectionsForCategoryAndDifficulty("Java 21", "Mid").size());
        assertEquals(10, curriculumService.getSubsectionsForCategoryAndDifficulty("Java 21", "Senior").size());

        assertEquals(225, curriculumService.getTotalSubsectionsCount());
        assertEquals(70, curriculumService.getTotalSubsectionsCount("Entry"));
        assertEquals(84, curriculumService.getTotalSubsectionsCount("Mid"));
        assertEquals(71, curriculumService.getTotalSubsectionsCount("Senior"));
    }

    @Test
    @DisplayName("Should generate difficulty-specific learning material depth")
    void testLearningContentDepth() {
        InterviewCurriculumService.SubsectionDef def = curriculumService.getSubsection("java-21-senior-java-21-virtual-threads-internals-and-continuation-queues");
        assertNotNull(def);

        LearningContentDto content = curriculumService.buildLearningContent(def, "Senior", false, false, 0, 0, 4);
        assertEquals("Senior", content.difficulty());
        assertTrue(content.introduction().toLowerCase().contains("senior"));
        assertTrue(content.detailedExplanation().toLowerCase().contains("mechanical sympathy") ||
                content.detailedExplanation().toLowerCase().contains("runtime"));
        assertTrue(content.keyConcepts().size() >= 3);
        assertNotNull(content.codeSnippet());
    }

    @Test
    @DisplayName("Should generate 10 difficulty-appropriate quiz questions")
    void testQuizQuestionsByDifficulty() {
        InterviewCurriculumService.SubsectionDef entryDef = curriculumService.getSubsectionsForCategoryAndDifficulty("Spring Boot", "Entry").get(0);
        InterviewCurriculumService.SubsectionDef seniorDef = curriculumService.getSubsectionsForCategoryAndDifficulty("Spring Boot", "Senior").get(0);

        List<InterviewCurriculumService.CuratedQuestion> entryQuestions = curriculumService.getCuratedQuizQuestions(entryDef, "Entry");
        List<InterviewCurriculumService.CuratedQuestion> seniorQuestions = curriculumService.getCuratedQuizQuestions(seniorDef, "Senior");

        assertEquals(10, entryQuestions.size());
        assertEquals(10, seniorQuestions.size());

        // Confirm question text and concepts differ
        assertNotEquals(entryQuestions.get(0).questionText(), seniorQuestions.get(0).questionText());
        assertTrue(entryQuestions.get(0).questionText().contains("introductory") || entryQuestions.get(0).questionText().contains("purpose"));
        assertTrue(seniorQuestions.get(0).questionText().contains("Senior") || seniorQuestions.get(0).questionText().contains("mechanical sympathy"));
    }
}

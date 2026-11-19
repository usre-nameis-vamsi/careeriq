package com.careeriq.resume.intelligence.service;

import com.careeriq.resume.intelligence.dto.AtsDimensionScore;
import com.careeriq.resume.intelligence.dto.AtsScoreBreakdownDto;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ResumeScoringService {

    public static final String SCORING_VERSION = "1.0.0";

    // CareerIQ's Heuristic Dimension Weights
    public static final double WEIGHT_STRUCTURE = 0.20;
    public static final double WEIGHT_SKILLS = 0.25;
    public static final double WEIGHT_KEYWORDS = 0.20;
    public static final double WEIGHT_EXPERIENCE = 0.15;
    public static final double WEIGHT_EDUCATION = 0.10;
    public static final double WEIGHT_CLARITY = 0.10;

    public record DimensionInputs(
            int structureScore,
            List<String> structureEvidence,
            List<String> structureTips,

            int skillsScore,
            List<String> skillsEvidence,
            List<String> skillsTips,

            int keywordScore,
            List<String> keywordEvidence,
            List<String> keywordTips,

            int experienceScore,
            List<String> experienceEvidence,
            List<String> experienceTips,

            int educationScore,
            List<String> educationEvidence,
            List<String> educationTips,

            int clarityScore,
            List<String> clarityEvidence,
            List<String> clarityTips
    ) {}

    public AtsScoreBreakdownDto computeAtsBreakdown(DimensionInputs inputs) {
        List<AtsDimensionScore> dimensions = new ArrayList<>();

        // 1. Structure (20%)
        double structurePoints = Math.round((inputs.structureScore() * WEIGHT_STRUCTURE) * 10.0) / 10.0;
        dimensions.add(new AtsDimensionScore(
                "Resume Structure & Parsing Compatibility",
                inputs.structureScore(),
                WEIGHT_STRUCTURE,
                structurePoints,
                getStructureExplanation(inputs.structureScore()),
                inputs.structureEvidence(),
                inputs.structureTips()
        ));

        // 2. Skills Relevance (25%)
        double skillsPoints = Math.round((inputs.skillsScore() * WEIGHT_SKILLS) * 10.0) / 10.0;
        dimensions.add(new AtsDimensionScore(
                "Skills Relevance & Coverage",
                inputs.skillsScore(),
                WEIGHT_SKILLS,
                skillsPoints,
                getSkillsExplanation(inputs.skillsScore()),
                inputs.skillsEvidence(),
                inputs.skillsTips()
        ));

        // 3. Keyword Alignment (20%)
        double keywordPoints = Math.round((inputs.keywordScore() * WEIGHT_KEYWORDS) * 10.0) / 10.0;
        dimensions.add(new AtsDimensionScore(
                "Keyword Alignment & ATS Matching",
                inputs.keywordScore(),
                WEIGHT_KEYWORDS,
                keywordPoints,
                getKeywordExplanation(inputs.keywordScore()),
                inputs.keywordEvidence(),
                inputs.keywordTips()
        ));

        // 4. Experience Relevance (15%)
        double expPoints = Math.round((inputs.experienceScore() * WEIGHT_EXPERIENCE) * 10.0) / 10.0;
        dimensions.add(new AtsDimensionScore(
                "Experience Relevance & Trajectory",
                inputs.experienceScore(),
                WEIGHT_EXPERIENCE,
                expPoints,
                getExperienceExplanation(inputs.experienceScore()),
                inputs.experienceEvidence(),
                inputs.experienceTips()
        ));

        // 5. Education & Certifications (10%)
        double eduPoints = Math.round((inputs.educationScore() * WEIGHT_EDUCATION) * 10.0) / 10.0;
        dimensions.add(new AtsDimensionScore(
                "Education & Certification Relevance",
                inputs.educationScore(),
                WEIGHT_EDUCATION,
                eduPoints,
                getEducationExplanation(inputs.educationScore()),
                inputs.educationEvidence(),
                inputs.educationTips()
        ));

        // 6. Content Quality & Clarity (10%)
        double clarityPoints = Math.round((inputs.clarityScore() * WEIGHT_CLARITY) * 10.0) / 10.0;
        dimensions.add(new AtsDimensionScore(
                "Content Quality, Impact & Action Verbs",
                inputs.clarityScore(),
                WEIGHT_CLARITY,
                clarityPoints,
                getClarityExplanation(inputs.clarityScore()),
                inputs.clarityEvidence(),
                inputs.clarityTips()
        ));

        // Total Overall Score (0-100)
        double totalPoints = structurePoints + skillsPoints + keywordPoints + expPoints + eduPoints + clarityPoints;
        int overallScore = Math.min(100, Math.max(0, (int) Math.round(totalPoints)));

        List<String> strengths = extractTopStrengths(dimensions);
        List<String> improvements = extractTopImprovements(dimensions);

        return new AtsScoreBreakdownDto(
                overallScore,
                SCORING_VERSION,
                AtsScoreBreakdownDto.METHODOLOGY_LABEL,
                AtsScoreBreakdownDto.DISCLAIMER,
                dimensions,
                strengths,
                improvements
        );
    }

    private String getStructureExplanation(int score) {
        if (score >= 85) return "Document sections, standard headings, and layout parse cleanly without table or multi-column disruption.";
        if (score >= 65) return "Standard headings are mostly recognized, but some formatting or non-standard naming may challenge strict parsers.";
        return "Unconventional section headings or structural issues detected that may impede automated applicant tracking parsers.";
    }

    private String getSkillsExplanation(int score) {
        if (score >= 85) return "Strong alignment with core competencies expected for the candidate's target job role.";
        if (score >= 65) return "Moderate skill coverage present, but several high-demand secondary proficiencies are absent.";
        return "Core technical skills appear scattered or missing key foundational frameworks for this domain.";
    }

    private String getKeywordExplanation(int score) {
        if (score >= 85) return "High semantic keyword density matching target industry vocabulary and search filters.";
        if (score >= 65) return "Moderate keyword alignment. Critical industry terms could be expressed more consistently.";
        return "Low keyword density. Important role-specific terminology was not detected in the extracted text.";
    }

    private String getExperienceExplanation(int score) {
        if (score >= 85) return "Solid experience track record with clear roles, responsibilities, and progression.";
        if (score >= 65) return "Relevant experience present, but could articulate technical scope and leadership more definitively.";
        return "Experience timeline or company context is ambiguous or brief.";
    }

    private String getEducationExplanation(int score) {
        if (score >= 80) return "Relevant degree and/or industry certifications clearly documented.";
        return "Academic credentials or professional certifications could be highlighted more prominently.";
    }

    private String getClarityExplanation(int score) {
        if (score >= 85) return "Statements use active verbs, concise language, and clear action-oriented phrasing.";
        if (score >= 65) return "Bullet points are readable but frequently describe passive duties rather than proactive impact.";
        return "Bullet points are weak or passive, needing restructuring with the Google XYZ / STAR framework.";
    }

    private List<String> extractTopStrengths(List<AtsDimensionScore> dims) {
        List<String> list = new ArrayList<>();
        for (AtsDimensionScore d : dims) {
            if (d.score() >= 80 && !d.evidenceUsed().isEmpty()) {
                list.add(d.dimensionName() + ": " + d.evidenceUsed().get(0));
            }
        }
        if (list.isEmpty()) {
            list.add("Document successfully parsed into digital text format.");
        }
        return list;
    }

    private List<String> extractTopImprovements(List<AtsDimensionScore> dims) {
        List<String> list = new ArrayList<>();
        for (AtsDimensionScore d : dims) {
            if (d.score() < 80 && !d.recommendations().isEmpty()) {
                list.add(d.recommendations().get(0));
            }
        }
        if (list.isEmpty()) {
            list.add("Continue expanding quantifiable impact metrics across recent work experience.");
        }
        return list;
    }
}

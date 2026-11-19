package com.careeriq.job.intelligence;

import com.careeriq.job.entity.Job;
import com.careeriq.job.entity.JobMatchAnalysis;
import com.careeriq.job.repository.JobMatchAnalysisRepository;
import com.careeriq.job.repository.JobRepository;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class JobMatchingService {

    private static final Logger log = LoggerFactory.getLogger(JobMatchingService.class);

    private final ResumeRepository resumeRepository;
    private final JobRepository jobRepository;
    private final JobMatchAnalysisRepository matchAnalysisRepository;
    private final JobDescriptionParserService parserService;
    private final JobSkillTaxonomyService taxonomyService;
    private final AuthService authService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JobMatchingService(
            ResumeRepository resumeRepository,
            JobRepository jobRepository,
            JobMatchAnalysisRepository matchAnalysisRepository,
            JobDescriptionParserService parserService,
            JobSkillTaxonomyService taxonomyService,
            AuthService authService) {
        this.resumeRepository = resumeRepository;
        this.jobRepository = jobRepository;
        this.matchAnalysisRepository = matchAnalysisRepository;
        this.parserService = parserService;
        this.taxonomyService = taxonomyService;
        this.authService = authService;
    }

    /**
     * Matches a candidate's resume with an existing persistent job by ID.
     */
    @Transactional
    public JobMatchAnalysisResultDto matchResumeWithJob(Long resumeId, Long jobId) {
        User user = authService.getRequiredCurrentUserEntity();

        Resume resume = resumeRepository.findByIdAndUserId(resumeId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));

        Job job = jobRepository.findAccessibleJobById(jobId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with ID: " + jobId));

        String jobDesc = (job.getDescription() != null && !job.getDescription().isBlank())
                ? job.getDescription()
                : job.getTitle() + " at " + job.getCompany() + ". Key requirements: " + (job.getRequiredSkills() != null ? job.getRequiredSkills() : "Software development");

        ParsedJobDescriptionDto parsedJd = parserService.parseJobDescription(
                job.getTitle(), job.getCompany(), jobDesc);

        return executeMatch(user, resume, job, parsedJd);
    }

    /**
     * Matches a candidate's resume with an ad-hoc pasted job description.
     */
    @Transactional
    public JobMatchAnalysisResultDto matchResumeWithDescription(Long resumeId, String targetTitle, String company, String rawDescription) {
        User user = authService.getRequiredCurrentUserEntity();

        Resume resume = resumeRepository.findByIdAndUserId(resumeId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));

        String sanitizedDesc = (rawDescription != null && !rawDescription.isBlank())
                ? rawDescription
                : (targetTitle != null ? targetTitle : "Software Engineering") + " position at " + (company != null ? company : "Target Company") + ". Responsibilities include developing software applications and systems.";

        ParsedJobDescriptionDto parsedJd = parserService.parseJobDescription(
                targetTitle != null ? targetTitle : "Target Job",
                company != null ? company : "Target Company",
                sanitizedDesc
        );

        return executeMatch(user, resume, null, parsedJd);
    }

    @Transactional(readOnly = true)
    public List<JobMatchAnalysisResultDto> getMatchHistory(int page, int limit) {
        User user = authService.getRequiredCurrentUserEntity();
        return matchAnalysisRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), PageRequest.of(page, limit))
                .stream()
                .map(this::mapEntityToDto)
                .toList();
    }

    private JobMatchAnalysisResultDto executeMatch(User user, Resume resume, Job job, ParsedJobDescriptionDto parsedJd) {
        String resumeText = getResumeFullText(resume);
        String resumeTextLower = resumeText.toLowerCase();

        List<RequirementMatchDetailDto> requirementDetails = new ArrayList<>();
        List<String> matchingSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        List<String> learningRecommendations = new ArrayList<>();

        // 1. Evaluate Mandatory / Required Skills
        int matchedMandatory = 0;
        List<String> requiredSkills = parsedJd.requiredSkills() != null ? parsedJd.requiredSkills() : List.of();
        int totalMandatory = requiredSkills.size();

        for (String reqSkill : requiredSkills) {
            boolean present = isSkillInResume(reqSkill, resumeTextLower);
            if (present) {
                matchedMandatory++;
                matchingSkills.add(reqSkill);
                String evidenceSnippet = extractEvidenceSnippet(reqSkill, resumeText);
                requirementDetails.add(new RequirementMatchDetailDto(
                        reqSkill,
                        "MANDATORY",
                        "MATCHED",
                        evidenceSnippet,
                        "Explicitly demonstrated in resume text.",
                        "Highlight production achievements and metrics utilizing " + reqSkill + "."
                ));
            } else {
                missingSkills.add(reqSkill);
                requirementDetails.add(new RequirementMatchDetailDto(
                        reqSkill,
                        "MANDATORY",
                        "NOT_FOUND_IN_RESUME",
                        "Not cited in resume",
                        "Mandatory requirement not detected in the extracted resume text.",
                        "If you possess hands-on proficiency with " + reqSkill + ", explicitly add it to your Technical Skills and Experience sections."
                ));
                learningRecommendations.add("Address critical gap: Implement or document practical experience with " + reqSkill);
            }
        }

        // 2. Evaluate Preferred Skills
        int matchedPreferred = 0;
        List<String> preferredSkills = parsedJd.preferredSkills() != null ? parsedJd.preferredSkills() : List.of();
        int totalPreferred = preferredSkills.size();

        for (String prefSkill : preferredSkills) {
            boolean present = isSkillInResume(prefSkill, resumeTextLower);
            if (present) {
                matchedPreferred++;
                matchingSkills.add(prefSkill);
                String evidenceSnippet = extractEvidenceSnippet(prefSkill, resumeText);
                requirementDetails.add(new RequirementMatchDetailDto(
                        prefSkill,
                        "PREFERRED",
                        "MATCHED",
                        evidenceSnippet,
                        "Supported by candidate resume profile.",
                        "Validates differentiator qualifications."
                ));
            } else {
                requirementDetails.add(new RequirementMatchDetailDto(
                        prefSkill,
                        "PREFERRED",
                        "NOT_FOUND_IN_RESUME",
                        "Not cited in resume",
                        "Preferred bonus qualification not detected in resume.",
                        "Consider acquiring introductory experience or completing hands-on labs in " + prefSkill + "."
                ));
            }
        }

        // 3. Dimensional Scoring
        int skillsScore = calculateSkillsScore(matchedMandatory, totalMandatory, matchedPreferred, totalPreferred);
        int mandatoryCoverageScore = totalMandatory > 0 ? (int) Math.round(((double) matchedMandatory / totalMandatory) * 100) : 100;
        int preferredCoverageScore = totalPreferred > 0 ? (int) Math.round(((double) matchedPreferred / totalPreferred) * 100) : 80;

        int expScore = evaluateExperienceScore(resume.getExperienceYears(), parsedJd.experienceMinYears());
        int kwScore = evaluateKeywordAlignment(resumeTextLower, parsedJd);
        int eduScore = evaluateEducationScore(resume.getEducation(), parsedJd.educationRequirements());

        // Formula: Skills (35%) + Experience (25%) + Keywords (20%) + Education (10%) + Mandatory Coverage (10%)
        double rawOverall = (skillsScore * 0.35)
                + (expScore * 0.25)
                + (kwScore * 0.20)
                + (eduScore * 0.10)
                + (mandatoryCoverageScore * 0.10);
        int overallScore = Math.min(100, Math.max(0, (int) Math.round(rawOverall)));

        String explanation = String.format(
                "CareerIQ Match Formula: (Skills 35%%: %d) + (Experience 25%%: %d) + (Keywords 20%%: %d) + (Education 10%%: %d) + (Mandatory Coverage 10%%: %d) = %d/100.",
                skillsScore, expScore, kwScore, eduScore, mandatoryCoverageScore, overallScore
        );

        // 4. Persist Match Analysis in PostgreSQL
        JobMatchAnalysis entity = new JobMatchAnalysis();
        entity.setUser(user);
        entity.setResume(resume);
        entity.setJob(job);
        entity.setJobTitle(parsedJd.jobTitle());
        entity.setCompanyName(parsedJd.company());
        entity.setOverallMatchScore(overallScore);
        entity.setSkillsMatchScore(skillsScore);
        entity.setExperienceRelevanceScore(expScore);
        entity.setKeywordAlignmentScore(kwScore);
        entity.setEducationAlignmentScore(eduScore);
        entity.setMandatoryCoverageScore(mandatoryCoverageScore);
        entity.setPreferredCoverageScore(preferredCoverageScore);
        entity.setScoreExplanation(explanation);
        entity.setRequirementsBreakdownJson(serializeJson(requirementDetails));
        entity.setMatchingSkillsJson(serializeJson(matchingSkills));
        entity.setMissingSkillsJson(serializeJson(missingSkills));
        entity.setLearningRecommendationsJson(serializeJson(learningRecommendations));

        JobMatchAnalysis saved = matchAnalysisRepository.save(entity);

        return new JobMatchAnalysisResultDto(
                saved.getId(),
                resume.getId(),
                job != null ? job.getId() : null,
                parsedJd.jobTitle(),
                parsedJd.company(),
                overallScore,
                skillsScore,
                expScore,
                kwScore,
                eduScore,
                mandatoryCoverageScore,
                preferredCoverageScore,
                explanation,
                requirementDetails,
                matchingSkills,
                missingSkills,
                learningRecommendations,
                saved.getCreatedAt() != null ? saved.getCreatedAt() : Instant.now()
        );
    }

    private boolean isSkillInResume(String skill, String resumeLower) {
        if (skill == null || skill.isBlank()) return false;
        String canonical = taxonomyService.canonicalize(skill).toLowerCase();
        Pattern pattern = Pattern.compile("\\b" + Pattern.quote(canonical) + "\\b");
        if (pattern.matcher(resumeLower).find()) {
            return true;
        }
        // Also check raw string
        Pattern rawPattern = Pattern.compile("\\b" + Pattern.quote(skill.toLowerCase()) + "\\b");
        return rawPattern.matcher(resumeLower).find();
    }

    private String extractEvidenceSnippet(String skill, String resumeText) {
        String lower = resumeText.toLowerCase();
        String skillLower = skill.toLowerCase();
        int idx = lower.indexOf(skillLower);
        if (idx == -1) {
            String canonical = taxonomyService.canonicalize(skill).toLowerCase();
            idx = lower.indexOf(canonical);
        }
        if (idx == -1) {
            return "Referenced in candidate profile qualifications.";
        }
        int start = Math.max(0, idx - 40);
        int end = Math.min(resumeText.length(), idx + skill.length() + 45);
        String snippet = resumeText.substring(start, end).replace("\n", " ").trim();
        return "… " + snippet + " …";
    }

    private int calculateSkillsScore(int matchedMandatory, int totalMandatory, int matchedPreferred, int totalPreferred) {
        if (totalMandatory == 0 && totalPreferred == 0) return 80;

        double mandatoryWeight = totalPreferred > 0 ? 0.75 : 1.0;
        double preferredWeight = totalPreferred > 0 ? 0.25 : 0.0;

        double mandatoryRatio = totalMandatory > 0 ? ((double) matchedMandatory / totalMandatory) : 1.0;
        double preferredRatio = totalPreferred > 0 ? ((double) matchedPreferred / totalPreferred) : 0.0;

        double score = (mandatoryRatio * mandatoryWeight + preferredRatio * preferredWeight) * 100;
        return (int) Math.round(score);
    }

    private int evaluateExperienceScore(Integer candidateYears, Integer requiredYears) {
        int cand = candidateYears != null ? candidateYears : 2;
        int req = requiredYears != null ? requiredYears : 3;

        if (cand >= req) {
            return Math.min(100, 85 + (cand - req) * 5);
        }
        int diff = req - cand;
        return Math.max(30, 85 - (diff * 15));
    }

    private int evaluateKeywordAlignment(String resumeLower, ParsedJobDescriptionDto parsedJd) {
        int matches = 0;
        int checks = 0;

        if (parsedJd.toolsAndPlatforms() != null) {
            for (String tool : parsedJd.toolsAndPlatforms()) {
                if (tool != null && !tool.isBlank()) {
                    checks++;
                    if (resumeLower.contains(tool.toLowerCase())) matches++;
                }
            }
        }
        if (parsedJd.domainKnowledge() != null) {
            for (String domain : parsedJd.domainKnowledge()) {
                if (domain != null && !domain.isBlank()) {
                    checks++;
                    if (resumeLower.contains(domain.toLowerCase())) matches++;
                }
            }
        }

        if (checks == 0) return 80;
        return (int) Math.round(((double) matches / checks) * 100);
    }

    private int evaluateEducationScore(String candidateEdu, String requiredEdu) {
        if (requiredEdu == null || requiredEdu.isBlank()) return 90;
        if (candidateEdu == null || candidateEdu.isBlank()) return 60;

        String cLower = candidateEdu.toLowerCase();
        String rLower = requiredEdu.toLowerCase();

        if (cLower.contains("master") || cLower.contains("phd") || cLower.contains("bachelor") || cLower.contains("b.tech") || cLower.contains("b.e.")) {
            if (rLower.contains("master") && !cLower.contains("master") && !cLower.contains("phd")) {
                return 75;
            }
            return 90;
        }
        return 70;
    }

    private String getResumeFullText(Resume r) {
        if (r.getExtractedText() != null && !r.getExtractedText().isBlank()) {
            return r.getExtractedText();
        }
        return String.format("%s %s %s %s %s",
                r.getCandidateName(), r.getTargetRole(), r.getSkills(),
                r.getEducation() != null ? r.getEducation() : "",
                r.getSummary() != null ? r.getSummary() : "");
    }

    private JobMatchAnalysisResultDto mapEntityToDto(JobMatchAnalysis entity) {
        List<RequirementMatchDetailDto> reqs = deserializeList(entity.getRequirementsBreakdownJson(), new TypeReference<List<RequirementMatchDetailDto>>() {});
        List<String> matching = deserializeList(entity.getMatchingSkillsJson(), new TypeReference<List<String>>() {});
        List<String> missing = deserializeList(entity.getMissingSkillsJson(), new TypeReference<List<String>>() {});
        List<String> learning = deserializeList(entity.getLearningRecommendationsJson(), new TypeReference<List<String>>() {});

        return new JobMatchAnalysisResultDto(
                entity.getId(),
                entity.getResume().getId(),
                entity.getJob() != null ? entity.getJob().getId() : null,
                entity.getJobTitle(),
                entity.getCompanyName(),
                entity.getOverallMatchScore(),
                entity.getSkillsMatchScore(),
                entity.getExperienceRelevanceScore(),
                entity.getKeywordAlignmentScore(),
                entity.getEducationAlignmentScore(),
                entity.getMandatoryCoverageScore(),
                entity.getPreferredCoverageScore(),
                entity.getScoreExplanation(),
                reqs,
                matching,
                missing,
                learning,
                entity.getCreatedAt()
        );
    }

    private String serializeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private <T> List<T> deserializeList(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception e) {
            return List.of();
        }
    }
}

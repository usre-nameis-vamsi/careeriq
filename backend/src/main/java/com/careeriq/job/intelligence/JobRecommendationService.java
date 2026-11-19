package com.careeriq.job.intelligence;

import com.careeriq.job.provider.JobPosting;
import com.careeriq.job.provider.JobProviderRegistry;
import com.careeriq.job.provider.JobSearchCriteria;
import com.careeriq.job.provider.JobSearchResponse;
import com.careeriq.resume.entity.Resume;
import com.careeriq.resume.exception.ResourceNotFoundException;
import com.careeriq.resume.repository.ResumeRepository;
import com.careeriq.security.AuthService;
import com.careeriq.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class JobRecommendationService {

    private final JobProviderRegistry providerRegistry;
    private final ResumeRepository resumeRepository;
    private final JobSkillTaxonomyService taxonomyService;
    private final AuthService authService;

    public JobRecommendationService(
            JobProviderRegistry providerRegistry,
            ResumeRepository resumeRepository,
            JobSkillTaxonomyService taxonomyService,
            AuthService authService) {
        this.providerRegistry = providerRegistry;
        this.resumeRepository = resumeRepository;
        this.taxonomyService = taxonomyService;
        this.authService = authService;
    }

    /**
     * Generates personalized job recommendations based on candidate's verified resume.
     */
    @Transactional(readOnly = true)
    public List<JobRecommendationDto> getRecommendations(Long resumeId, Integer limit) {
        User user = authService.getRequiredCurrentUserEntity();
        int maxResults = (limit != null && limit > 0 && limit <= 50) ? limit : 15;

        Resume resume;
        if (resumeId != null) {
            resume = resumeRepository.findByIdAndUserId(resumeId, user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));
        } else {
            List<Resume> userResumes = resumeRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
            if (userResumes.isEmpty()) {
                return List.of();
            }
            resume = userResumes.get(0);
        }

        String targetRole = resume.getTargetRole() != null && !resume.getTargetRole().isBlank()
                ? resume.getTargetRole()
                : "Software Engineer";

        // Query available live feeds with candidate target role
        JobSearchResponse searchResp = providerRegistry.search(
                new JobSearchCriteria(targetRole, null, null, "ALL", "ALL", "ALL", 1, 30, "all")
        );

        List<JobPosting> candidates = new ArrayList<>(searchResp.jobs());
        // If query returned few jobs, also search by primary skill (e.g. Java)
        if (candidates.size() < 5 && resume.getSkills() != null && !resume.getSkills().isBlank()) {
            String firstSkill = resume.getSkills().split("[,;]")[0].trim();
            JobSearchResponse skillResp = providerRegistry.search(
                    new JobSearchCriteria(firstSkill, null, null, "ALL", "ALL", "ALL", 1, 20, "all")
            );
            candidates.addAll(skillResp.jobs());
        }

        String resumeText = getResumeFullText(resume).toLowerCase();
        List<String> resumeSkills = taxonomyService.extractKnownSkills(resumeText);
        Set<String> resumeSkillSet = new HashSet<>(resumeSkills.stream().map(String::toLowerCase).toList());

        List<JobRecommendationDto> recommendations = new ArrayList<>();
        Set<String> seenJobs = new HashSet<>();

        for (JobPosting job : candidates) {
            String jobKey = (job.canonicalUrl() != null && !job.canonicalUrl().isBlank())
                    ? job.canonicalUrl()
                    : job.title().toLowerCase() + "|" + job.company().toLowerCase();

            if (seenJobs.contains(jobKey)) continue;
            seenJobs.add(jobKey);

            List<String> matching = new ArrayList<>();
            List<String> missing = new ArrayList<>();

            List<String> jobSkills = new ArrayList<>();
            if (job.requiredSkills() != null) jobSkills.addAll(job.requiredSkills());
            if (job.preferredSkills() != null) jobSkills.addAll(job.preferredSkills());

            // If job had no tagged skills, extract from description
            if (jobSkills.isEmpty()) {
                jobSkills = taxonomyService.extractKnownSkills(job.description());
            }

            for (String js : jobSkills) {
                String jsLower = js.toLowerCase();
                if (resumeSkillSet.contains(jsLower) || resumeText.contains(jsLower)) {
                    matching.add(js);
                } else {
                    missing.add(js);
                }
            }

            int matchPct = calculateMatchPercentage(matching.size(), jobSkills.size(), resume.getTargetRole(), job.title());
            String category = categorize(matchPct);
            String priority = matchPct >= 80 ? "HIGH" : (matchPct >= 65 ? "MEDIUM" : "LOW");

            String reason = String.format(
                    "Matches %d verified skills in your resume (%s). %s",
                    matching.size(),
                    matching.isEmpty() ? "role alignment" : String.join(", ", matching.stream().limit(3).toList()),
                    missing.isEmpty() ? "Zero critical skill gaps detected." : "Key skill gap: " + String.join(", ", missing.stream().limit(2).toList())
            );

            recommendations.add(new JobRecommendationDto(
                    job.id(),
                    job.externalJobId(),
                    job.providerName(),
                    job.title(),
                    job.company(),
                    job.location(),
                    job.workArrangement(),
                    job.salaryRange(),
                    job.applicationUrl(),
                    matchPct,
                    category,
                    reason,
                    matching,
                    missing.stream().limit(4).toList(),
                    priority,
                    job.isSaved()
            ));
        }

        // Sort descending by match percentage
        recommendations.sort(Comparator.comparingInt(JobRecommendationDto::matchPercentage).reversed());

        return recommendations.stream().limit(maxResults).toList();
    }

    private int calculateMatchPercentage(int matchedCount, int totalSkills, String targetRole, String jobTitle) {
        int base = totalSkills > 0 ? (int) Math.round(((double) matchedCount / totalSkills) * 70) : 55;
        // Role title bonus
        if (targetRole != null && jobTitle != null) {
            String tr = targetRole.toLowerCase();
            String jt = jobTitle.toLowerCase();
            if (jt.contains(tr) || tr.contains(jt)) {
                base += 20;
            } else if (jt.contains("software") || jt.contains("developer") || jt.contains("engineer")) {
                base += 10;
            }
        }
        return Math.min(95, Math.max(30, base));
    }

    private String categorize(int score) {
        if (score >= 80) return "STRONG_MATCH";
        if (score >= 65) return "GOOD_MATCH";
        if (score >= 50) return "POTENTIAL_MATCH";
        return "LOW_MATCH";
    }

    private String getResumeFullText(Resume r) {
        if (r.getExtractedText() != null && !r.getExtractedText().isBlank()) {
            return r.getExtractedText();
        }
        return String.format("%s %s %s %s",
                r.getCandidateName(), r.getTargetRole(), r.getSkills(),
                r.getSummary() != null ? r.getSummary() : "");
    }
}

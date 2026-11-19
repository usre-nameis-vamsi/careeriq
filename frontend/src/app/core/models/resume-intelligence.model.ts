export interface AtsDimensionScore {
  dimensionName: string;
  score: number;
  weight: number;
  pointsEarned: number;
  explanation: string;
  evidenceUsed: string[];
  recommendations: string[];
}

export interface AtsScoreBreakdown {
  overallScore: number;
  scoringVersion: string;
  methodologyLabel: string;
  disclaimer: string;
  dimensions: AtsDimensionScore[];
  strengths: string[];
  improvements: string[];
}

export interface Finding {
  finding: string;
  explanation: string;
  severity: 'INFO' | 'WARNING' | 'CRITICAL' | 'EXCELLENT';
  supportingEvidence: string;
  relevantSection: string;
  recommendedAction: string;
  confidenceLevel: string;
}

export interface ExtractedResumeData {
  personalInfo: {
    fullName: string;
    email: string;
    phone: string;
    location?: string;
    linkedinUrl?: string;
    githubUrl?: string;
    portfolioUrl?: string;
  };
  summary: {
    summaryText: string;
    currentRole: string;
    careerObjective: string;
    mainDomain: string;
  };
  technicalSkills: {
    programmingLanguages: string[];
    frameworksAndLibraries: string[];
    databases: string[];
    cloudPlatforms: string[];
    developmentTools: string[];
    testingTools: string[];
    otherCompetencies: string[];
  };
  experience: Array<{
    company: string;
    jobTitle: string;
    employmentPeriod: string;
    responsibilities: string[];
    achievements: string[];
    technologiesUsed: string[];
  }>;
  education: Array<{
    institution: string;
    degree: string;
    specialization: string;
    graduationYear: string;
    academicDetails?: string;
  }>;
  projects: Array<{
    name: string;
    description: string;
    technologyStack: string[];
    responsibilities: string[];
    measurableResults?: string;
  }>;
  certifications: Array<{
    name: string;
    issuingOrganization: string;
    issueDate?: string;
  }>;
  additionalSectionsDetected: string[];
  parsingConfidence: string;
}

export interface SkillGapItem {
  skillName: string;
  category: string;
  priority: 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';
  status: 'PRESENT_IN_RESUME' | 'PARTIALLY_DEMONSTRATED' | 'NOT_FOUND_IN_RESUME' | 'REQUIRES_USER_CONFIRMATION';
  resumeEvidence: string;
  learningRecommendation: string;
}

export interface SkillGapResponse {
  resumeId: number;
  targetRole: string;
  totalSkillsEvaluated: number;
  matchedSkillsCount: number;
  missingSkillsCount: number;
  gaps: SkillGapItem[];
  priorityLearningRoadmap: string[];
}

export interface JobMatchRequest {
  jobId?: number;
  jobDescription?: string;
  targetRole?: string;
}

export interface JobMatchResponse {
  resumeId: number;
  jobId?: number;
  targetJobTitle: string;
  company: string;
  overallMatchPercentage: number;
  matchingRequirements: string[];
  missingRequirements: string[];
  partiallyMatchingRequirements: string[];
  skillsToImprove: SkillGapItem[];
  sectionsNeedingAttention: string[];
  recommendationSummary: string;
}

export interface OptimizationSuggestion {
  id: number;
  resumeId: number;
  sectionName: string;
  originalText: string;
  suggestedText: string;
  reasonForChange: string;
  keywordsImproved: string[];
  evidenceStatus: 'PRESERVED' | 'NEEDS_USER_METRICS' | 'CLARIFIED';
  status: 'PENDING' | 'ACCEPTED' | 'REJECTED';
  createdAt: string;
}

export interface ResumeAnalysisRequest {
  analysisMode?: 'GENERAL' | 'TARGET_ROLE' | 'SPECIFIC_JOB' | 'OPTIMIZATION' | 'SKILL_GAP';
  targetRole?: string;
  jobId?: number;
  jobDescription?: string;
}

export interface ResumeAnalysisResponse {
  id: number;
  resumeId: number;
  analysisMode: string;
  status: string;
  overallAtsScore: number;
  atsBreakdown: AtsScoreBreakdown;
  structuredData: ExtractedResumeData;
  findings: Finding[];
  skillGaps: SkillGapItem[];
  jobMatch?: JobMatchResponse;
  optimizationSuggestions: OptimizationSuggestion[];
  createdAt: string;
}

export interface ResumeIntelligenceSummary {
  resumeId: number;
  resumeTitle: string;
  candidateName: string;
  targetRole: string;
  extractionStatus: string;
  hasDocumentFile: boolean;
  latestOverallAtsScore?: number;
  latestAtsBreakdown?: AtsScoreBreakdown;
  totalAnalysesCount: number;
  pendingOptimizationsCount: number;
  lastAnalyzedAt?: string;
  detectedTopSkills: string[];
}

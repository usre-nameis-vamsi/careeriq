export interface Job {
  id: number;
  title: string;
  company: string;
  location?: string;
  employmentType?: string;
  experienceLevel?: string;
  salaryRange?: string;
  description: string;
  requirements?: string;
  skills?: string;
  requiredSkills?: string;
  preferredSkills?: string;
  applicationUrl?: string;
  canonicalUrl?: string;
  employerLogoUrl?: string;
  providerName?: string;
  externalJobId?: string;
  lastVerifiedAt?: string;
  jobStatus?: string;
  workArrangement?: string;
  isRemote?: boolean;
  isSaved?: boolean;
  postedDate?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface JobCreateRequest {
  title: string;
  company: string;
  location?: string;
  employmentType?: string;
  experienceLevel?: string;
  salaryRange?: string;
  description: string;
  requirements?: string;
  skills?: string;
  requiredSkills?: string;
  preferredSkills?: string;
  applicationUrl?: string;
  isRemote?: boolean;
}

export interface JobUpdateRequest {
  title?: string;
  company?: string;
  location?: string;
  employmentType?: string;
  experienceLevel?: string;
  salaryRange?: string;
  description?: string;
  requiredSkills?: string;
  preferredSkills?: string;
  applicationUrl?: string;
  isRemote?: boolean;
  status?: string;
}

export interface JobFilter {
  keyword?: string;
  location?: string;
  type?: string;
  experienceLevel?: string;
  remoteOnly?: boolean;
  savedOnly?: boolean;
}

export interface JobPosting {
  id?: number;
  externalJobId: string;
  providerName: string;
  title: string;
  company: string;
  location: string;
  workArrangement: string;
  employmentType: string;
  experienceLevel: string;
  salaryRange?: string;
  salaryMin?: number;
  salaryMax?: number;
  salaryCurrency?: string;
  description: string;
  requiredSkills: string[];
  preferredSkills: string[];
  applicationUrl?: string;
  canonicalUrl?: string;
  employerLogoUrl?: string;
  postedDate?: string;
  expiresAt?: string;
  lastVerifiedAt?: string;
  status: string;
  isSaved: boolean;
  isApplied: boolean;
  eligibilityBadge?: string;
}

export interface JobSearchCriteria {
  query?: string;
  location?: string;
  country?: string;
  workArrangement?: string;
  employmentType?: string;
  experienceLevel?: string;
  page?: number;
  limit?: number;
  providerId?: string;
}

export interface JobSearchResponse {
  jobs: JobPosting[];
  totalResults: number;
  page: number;
  limit: number;
  totalPages: number;
  providerAttribution: string;
  query?: string;
  isLiveFeed: boolean;
  lastVerifiedAt: string;
}

export interface JobProviderStatus {
  providerId: string;
  providerName: string;
  configured: boolean;
  status: string; // AVAILABLE, NOT_CONFIGURED, ERROR, DISABLED
  message: string;
  requiresApiKey: boolean;
  missingCredentials: string[];
  lastCheckedAt: string;
  lastSuccessfulConnection?: string;
  lastFailureTime?: string;
  httpStatus?: number;
  errorCategory?: string;
}

export interface ParsedJobDescription {
  jobTitle: string;
  company: string;
  location: string;
  workArrangement: string;
  employmentType: string;
  experienceMinYears?: number;
  experiencePreferredYears?: number;
  requiredSkills: string[];
  preferredSkills: string[];
  responsibilities: string[];
  educationRequirements?: string;
  certifications: string[];
  toolsAndPlatforms: string[];
  domainKnowledge: string[];
  isAiParsed: boolean;
}

export interface RequirementMatchDetail {
  requirement: string;
  requirementType: string; // MANDATORY, PREFERRED, OPTIONAL
  matchStatus: string;     // MATCHED, PARTIALLY_MATCHED, NOT_FOUND_IN_RESUME, NEEDS_USER_CONFIRMATION
  supportingEvidence: string;
  explanation: string;
  recommendedAction: string;
}

export interface JobMatchAnalysisResult {
  id?: number;
  resumeId: number;
  jobId?: number;
  jobTitle: string;
  companyName: string;
  overallMatchScore: number;
  skillsMatchScore: number;
  experienceRelevanceScore: number;
  keywordAlignmentScore: number;
  educationAlignmentScore: number;
  mandatoryCoverageScore: number;
  preferredCoverageScore: number;
  scoreCalculationExplanation: string;
  requirements: RequirementMatchDetail[];
  matchingSkills: string[];
  missingSkills: string[];
  learningRecommendations: string[];
  createdAt: string;
}

export interface MatchDescriptionRequest {
  resumeId: number;
  targetTitle?: string;
  company?: string;
  description: string;
}

export interface JobRecommendation {
  jobId?: number;
  externalJobId: string;
  providerName: string;
  title: string;
  company: string;
  location: string;
  workArrangement: string;
  salaryRange?: string;
  applicationUrl?: string;
  matchPercentage: number;
  category: string; // STRONG_MATCH, GOOD_MATCH, POTENTIAL_MATCH, LOW_MATCH
  recommendationReason: string;
  matchingSkills: string[];
  criticalMissingSkills: string[];
  applicationPriority: string; // HIGH, MEDIUM, LOW
  isSaved: boolean;
}

export interface SkillDemandItem {
  skillName: string;
  category: string;
  count: number;
  percentage: number;
}

export interface MarketOverview {
  sampleSize: number;
  providerSources: string[];
  collectionPeriod: string;
  remotePercentage: number;
  topLanguages: SkillDemandItem[];
  topFrameworks: SkillDemandItem[];
  topDatabases: SkillDemandItem[];
  topCloudTools: SkillDemandItem[];
  topAiMlTools: SkillDemandItem[];
  disclaimer: string;
  lastRefreshedAt: string;
}

export interface JobSearchHistoryItem {
  id: number;
  query?: string;
  location?: string;
  workArrangement?: string;
  experienceLevel?: string;
  providerUsed?: string;
  resultsCount: number;
  searchedAt: string;
}

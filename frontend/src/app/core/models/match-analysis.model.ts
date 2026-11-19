export interface MatchAnalysisRequest {
  resumeId?: number;
  jobId?: number;
  jobDescription?: string;
  targetRole?: string;
}

export interface MatchAnalysisResponse {
  id: number;
  resumeId?: number;
  resumeTitle?: string;
  jobId?: number;
  jobTitle?: string;
  company?: string;
  targetRole?: string;
  overallScore: number;
  technicalSkillsScore: number;
  keywordCoverageScore: number;
  experienceScore: number;
  matchedSkills: string[];
  missingSkills: string[];
  matchedKeywords: string[];
  missingKeywords: string[];
  strengths: string[];
  weaknesses: string[];
  actionableRecommendations: string[];
  suggestedBulletPoints: string[];
  analyzedAt: string;
}

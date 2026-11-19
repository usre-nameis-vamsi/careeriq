export interface ResumeItem {
  id: string;
  title: string;
  targetRole: string;
  updatedAt: string;
  fileSize: string;
  matchScore?: number;
  skillsExtracted: string[];
}

export interface JobItem {
  id: string;
  title: string;
  company: string;
  location: string;
  salaryRange?: string;
  type: 'Full-time' | 'Remote' | 'Contract' | 'Hybrid';
  matchScore: number;
  tags: string[];
  postedDaysAgo: number;
}

export interface MatchAnalysisItem {
  id: string;
  jobTitle: string;
  targetCompany: string;
  resumeUsed: string;
  overallScore: number;
  strengths: string[];
  missingKeywords: string[];
  suggestedBulletPoints: string[];
  analyzedAt: string;
}

export interface ApplicationItem {
  id: string;
  company: string;
  role: string;
  status: 'Draft' | 'Applied' | 'Screening' | 'Interview' | 'Offer' | 'Rejected';
  appliedDate: string;
  nextStep?: string;
  salaryNote?: string;
}

export interface InterviewTopic {
  id: string;
  role: string;
  category: 'System Design' | 'Behavioral' | 'Java & Spring' | 'TypeScript & Angular' | 'Algorithms';
  questionCount: number;
  difficulty: 'Entry' | 'Mid' | 'Senior' | 'Lead';
}

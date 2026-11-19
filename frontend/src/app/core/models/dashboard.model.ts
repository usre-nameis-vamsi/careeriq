export interface DashboardSummaryDto {
  totalResumes: number;
  totalJobs: number;
  savedJobsCount: number;
  totalApplications: number;
  activeApplications: number;
  interviewStageApplications: number;
  offerCount: number;
  totalMatchAnalyses: number;
  averageAtsScore: number;
  interviewQuestionsCompleted: number;
  totalInterviewQuestions: number;
  interviewCompletionRate: number;
}

export interface DashboardAnalyticsDto {
  stageCounts: { [stage: string]: number };
  recentMatchScores: number[];
  categoryProgress: { [category: string]: number };
}

export interface RecentActivityDto {
  id: string;
  type: string;
  title: string;
  description: string;
  timestamp: string;
  referenceId?: string;
  icon: string;
}

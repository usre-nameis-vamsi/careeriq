export type ApplicationStage =
  | 'SAVED'
  | 'APPLIED'
  | 'RESUME_SCREENING'
  | 'ASSESSMENT'
  | 'TECHNICAL_INTERVIEW'
  | 'HR_INTERVIEW'
  | 'OFFER_RECEIVED'
  | 'REJECTED'
  | 'WITHDRAWN';

export interface ApplicationDto {
  id: number;
  company: string;
  companyName?: string;
  roleTitle: string;
  jobTitle?: string;
  jobLocation?: string;
  salary?: string;
  expectedSalary?: string;
  stage: ApplicationStage;
  currentStage?: ApplicationStage;
  applicationDate?: string;
  jobUrl?: string;
  recruiterName?: string;
  recruiterEmail?: string;
  recruiterContact?: string;
  notes?: string;
  nextStep?: string;
  followUpDate?: string;
  nextFollowUpDate?: string;
  resumeId?: number;
  resumeTitle?: string;
  jobId?: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface ApplicationHistoryDto {
  id: number;
  fromStage?: ApplicationStage;
  toStage: ApplicationStage;
  note?: string;
  changedAt: string;
}

export interface ApplicationCreateRequest {
  company: string;
  companyName?: string;
  roleTitle: string;
  jobTitle?: string;
  jobLocation?: string;
  salary?: string;
  expectedSalary?: string;
  stage?: ApplicationStage;
  applicationDate?: string;
  jobUrl?: string;
  recruiterName?: string;
  recruiterEmail?: string;
  recruiterContact?: string;
  notes?: string;
  nextStep?: string;
  followUpDate?: string;
  resumeId?: number;
  jobId?: number;
}

export interface ApplicationUpdateRequest {
  company?: string;
  companyName?: string;
  roleTitle?: string;
  jobTitle?: string;
  jobLocation?: string;
  salary?: string;
  expectedSalary?: string;
  stage?: ApplicationStage;
  applicationDate?: string;
  jobUrl?: string;
  recruiterName?: string;
  recruiterEmail?: string;
  recruiterContact?: string;
  notes?: string;
  nextStep?: string;
  followUpDate?: string;
  resumeId?: number;
  jobId?: number;
}

export interface StageUpdateRequest {
  stage: ApplicationStage;
  note?: string;
}

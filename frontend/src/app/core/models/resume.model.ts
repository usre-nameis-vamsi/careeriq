export type ExtractionStatus = 'PENDING' | 'COMPLETED' | 'FAILED';

export interface Resume {
  id: number;
  title: string;
  candidateName: string;
  candidateEmail: string;
  candidatePhone?: string;
  targetRole: string;
  summary?: string;
  skills: string;
  experienceYears: number;
  education?: string;
  fileOriginalName?: string;
  fileContentType?: string;
  fileSizeBytes?: number;
  extractionStatus: ExtractionStatus;
  extractionError?: string;
  hasFile: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ResumeDetail extends Resume {
  extractedText?: string;
}

export interface ResumeCreateRequest {
  title: string;
  candidateName: string;
  candidateEmail: string;
  candidatePhone?: string;
  targetRole: string;
  summary?: string;
  skills: string;
  experienceYears: number;
  education?: string;
}

export interface ResumeUpdateRequest {
  title: string;
  candidateName: string;
  candidateEmail: string;
  candidatePhone?: string;
  targetRole: string;
  summary?: string;
  skills: string;
  experienceYears: number;
  education?: string;
}

export interface ParsedResumePreview {
  suggestedTitle: string;
  candidateName: string;
  candidateEmail: string;
  candidatePhone: string;
  targetRole: string;
  summary: string;
  skills: string;
  experienceYears: number;
  education: string;
  extractedText: string;
  fileOriginalName: string;
  fileSizeBytes: number;
  fileContentType: string;
  extractionStatus: ExtractionStatus;
  extractionError?: string;
}

export interface ResumeCountResponse {
  count: number;
}

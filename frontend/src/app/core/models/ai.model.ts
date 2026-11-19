export type AiTaskType =
  | 'GENERAL'
  | 'RESUME_OPTIMIZATION'
  | 'JOB_ANALYSIS'
  | 'INTERVIEW_PREP'
  | 'ATS_SCORING';

export type AiConnectionStatus =
  | 'NOT_CONFIGURED'
  | 'CONFIGURED_NOT_TESTED'
  | 'CONFIGURED_VERIFIED'
  | 'UNAVAILABLE';

export interface AiStatusResponse {
  provider: string;
  configured: boolean;
  model: string;
  connectionStatus: AiConnectionStatus;
  lastCheckedAt?: string;
  maskedKey?: string;
  message?: string;
}

export interface AiRequest {
  prompt: string;
  taskType?: AiTaskType;
  context?: string;
  temperature?: number;
  maxOutputTokens?: number;
}

export interface AiResponse {
  generatedText: string;
  provider: string;
  model: string;
  executionTimeMs: number;
  promptTokens?: number;
  completionTokens?: number;
  totalTokens?: number;
  finishReason?: string;
  createdAt: string;
}

export interface AiErrorResponse {
  error: string;
  message: string;
  timestamp?: string;
}

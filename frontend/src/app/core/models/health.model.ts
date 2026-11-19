export interface HealthCheckResponse {
  status: string;
  service: string;
  version: string;
  timestamp: string;
  environment: string;
}

export interface BackendConnectionState {
  status: 'CONNECTING' | 'CONNECTED' | 'DISCONNECTED';
  data?: HealthCheckResponse;
  errorMessage?: string;
  lastChecked?: Date;
  responseTimeMs?: number;
}

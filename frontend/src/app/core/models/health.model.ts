export interface HealthCheckResponse {
  status: string;
  service: string;
  version: string;
  timestamp: string;
  environment: string;
}

export type BackendConnectionStatus = 'CONNECTING' | 'WAKING_UP' | 'CONNECTED' | 'DISCONNECTED';

export type HealthErrorKind = 'TIMEOUT' | 'UNAVAILABLE' | 'HTTP_ERROR';

export interface BackendConnectionState {
  status: BackendConnectionStatus;
  statusLabel?: string;
  statusDetail?: string;
  data?: HealthCheckResponse;
  errorMessage?: string;
  errorDetail?: string;
  errorKind?: HealthErrorKind;
  httpStatus?: number;
  attempt?: number;
  elapsedSeconds?: number;
  lastChecked?: Date;
  responseTimeMs?: number;
}

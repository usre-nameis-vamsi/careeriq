import { HttpErrorResponse } from '@angular/common/http';
import { TimeoutError } from 'rxjs';

export const SERVICE_UNAVAILABLE_MESSAGE =
  'Service is temporarily unavailable. Please try again in a moment.';

export const REQUEST_TIMEOUT_MESSAGE =
  'The request took too long to respond. Please try again in a moment.';

export const INTERNAL_ERROR_MESSAGE =
  'Something went wrong while processing your request. Please try again in a moment.';

const TECHNICAL_PATTERNS = [
  /https?:\/\//i,
  /http failure response/i,
  /unknown error/i,
  /\bHTTP\s+(undefined|\d{3})\b/i,
  /java\./i,
  /org\.springframework/i,
  /Exception:/i,
  /at\s+[a-z0-9_.]+\(/i,
  /mvnw/i,
  /localhost:\d+/i
];

export function isCleanUserMessage(message: unknown): message is string {
  if (typeof message !== 'string') {
    return false;
  }
  const trimmed = message.trim();
  if (!trimmed) {
    return false;
  }
  return !TECHNICAL_PATTERNS.some((pattern) => pattern.test(trimmed));
}

export function getCleanServerMessage(error: unknown): string | null {
  const candidate = (error as { error?: { message?: unknown } })?.error?.message;
  return isCleanUserMessage(candidate) ? candidate.trim() : null;
}

export function formatFriendlyError(
  error: unknown,
  fallbackMessage = 'Unable to complete your request right now. Please try again.'
): string {
  if (error instanceof TimeoutError || (error as { name?: string })?.name === 'TimeoutError') {
    return REQUEST_TIMEOUT_MESSAGE;
  }

  const status = (error as { status?: unknown })?.status;

  if (status === 0 || status === 502 || status === 503 || status === 504 || status === 200) {
    return SERVICE_UNAVAILABLE_MESSAGE;
  }

  if (status === 401) {
    return getCleanServerMessage(error) || 'Authentication required. Please sign in and try again.';
  }

  if (status === 403) {
    return getCleanServerMessage(error) || 'You do not have permission to perform this action.';
  }

  if (status === 500) {
    return INTERNAL_ERROR_MESSAGE;
  }

  if (status === 429) {
    return getCleanServerMessage(error) || 'Too many requests. Please wait a moment and try again.';
  }

  const cleanServerMsg = getCleanServerMessage(error);
  if (cleanServerMsg) {
    return cleanServerMsg;
  }

  if (error instanceof HttpErrorResponse) {
    return fallbackMessage;
  }

  if (error instanceof Error && isCleanUserMessage(error.message)) {
    return error.message.trim();
  }

  return fallbackMessage;
}

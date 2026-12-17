import { api } from './client';
import type { Feedback } from './sessions';

/** The second attempt for one question. turnId is the original question's turn. */
export interface RetryAttempt {
  turnId: string;
  answer: string;
  feedback: Feedback;
}

export function fetchRetries(id: string) {
  return api<{ retries: RetryAttempt[] }>(`/sessions/${id}/retries`);
}

export function retryQuestion(id: string, turnId: string, answer: string, clientTurnId: string) {
  return api<RetryAttempt>(`/sessions/${id}/retry`, { method: 'POST', body: { turnId, answer, clientTurnId } });
}
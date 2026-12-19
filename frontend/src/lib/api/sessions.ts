import type { ClaimStatus } from '../../components/ui/ClaimBadge';
import { api } from './client';

export interface Today {
  used: number;
  limit: number;
  resumeReady: boolean;
  difficulty: string;
}

export interface Feedback {
  correctness: number;
  depth: number;
  clarity: number;
  reason: string;
  wentWell: string[];
  improve: string[];
  betterOutline: string;
}

export interface Turn {
  id: string;
  seq: number;
  question: string;
  answer: string | null;
  followUp: boolean;
  evalStatus: 'pending' | 'scored' | 'failed' | 'skipped';
  feedback: Feedback | null;
}

export interface Interview {
  id: string;
  round: string;
  difficulty: string;
  state: string;
  status: 'active' | 'completed' | 'abandoned';
  questionNumber: number;
  questionCount: number;
  turns: Turn[];
  claims: { id: string; text: string; status: ClaimStatus }[];
}

export function fetchToday() {
  return api<Today>('/sessions/today');
}

/** focus is optional: up to 5 skills or claims to ask about first. The server keeps at most 5. */
export function createSession(roundType: string, difficulty: string, focus?: string[]) {
  const body = focus && focus.length > 0 ? { roundType, difficulty, focus } : { roundType, difficulty };
  return api<{ id: string; remaining: number }>('/sessions', { method: 'POST', body });
}

export function fetchInterview(id: string) {
  return api<Interview>(`/sessions/${id}`);
}

export function beginInterview(id: string) {
  return api<Interview>(`/sessions/${id}/begin`, { method: 'POST' });
}

export function submitAnswer(id: string, answer: string, clientTurnId: string) {
  return api<Interview>(`/sessions/${id}/answers`, { method: 'POST', body: { answer, clientTurnId } });
}

export function skipQuestion(id: string) {
  return api<Interview>(`/sessions/${id}/skip`, { method: 'POST' });
}

export function finishInterview(id: string) {
  return api<Interview>(`/sessions/${id}/finish`, { method: 'POST' });
}
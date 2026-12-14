import { api } from './client';

export interface Today {
  used: number;
  limit: number;
  resumeReady: boolean;
  difficulty: string;
}

export function fetchToday() {
  return api<Today>('/sessions/today');
}

export function createSession(roundType: string, difficulty: string) {
  return api<{ id: string; remaining: number }>('/sessions', { method: 'POST', body: { roundType, difficulty } });
}
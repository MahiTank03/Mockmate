import { api } from './client';

export interface HistoryItem {
  id: string;
  round: string;
  difficulty: string;
  status: 'completed' | 'abandoned';
  startedAt: string;
  endedAt: string | null;
  overall: number | null;
  answered: number;
  claimsDefended: number;
  claimsTested: number;
}

export interface HistoryResult {
  total: number;
  page: number;
  pageSize: number;
  sessions: HistoryItem[];
}

export interface ActiveSession {
  id: string;
  round: string;
  difficulty: string;
  startedAt: string;
}

export interface HistoryQuery {
  /** Empty string means all rounds. */
  round: string;
  /** 0 means all time. */
  days: number;
  page: number;
}

export function fetchHistory({ round, days, page }: HistoryQuery) {
  const query = new URLSearchParams({ page: String(page) });
  if (round) query.set('round', round);
  if (days > 0) query.set('days', String(days));
  return api<HistoryResult>(`/sessions?${query.toString()}`);
}

export function fetchActive() {
  return api<{ session: ActiveSession | null }>('/sessions/active');
}
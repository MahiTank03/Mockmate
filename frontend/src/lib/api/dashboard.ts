import type { ReportStep, ReportTopic } from './report';
import { api } from './client';

export interface TrendPoint {
  label: string;
  date: string;
  overall: number;
}

export interface Readiness {
  label: string;
  headline: string;
  text: string;
  sessions: number;
}

export interface Dashboard {
  sessionsCompleted: number;
  sessionsThisWeek: number;
  averageScore: number | null;
  averageNote: string | null;
  claimsDefended: number;
  claimsTested: number;
  lastSessionAt: string | null;
  trend: TrendPoint[];
  topics: ReportTopic[];
  readiness: Readiness;
  nextSteps: ReportStep[];
  /** Average gain from first to second try, or null when nothing was retried. */
  retryImprovement: number | null;
  retriedQuestions: number;
}

export function fetchDashboard() {
  return api<Dashboard>('/dashboard');
}
import type { ClaimStatus } from '../../components/ui/ClaimBadge';
import { api } from './client';

export interface ReportClaim {
  text: string;
  kind: string | null;
  status: ClaimStatus;
  evidence: string | null;
  better: string | null;
}

export interface ReportTopic {
  name: string;
  answers: number;
  /** null means "not enough data" */
  average: number | null;
}

export interface ReportStep {
  title: string;
  text: string;
  /** The round that practises this step, when it can be started as a session. */
  round?: string | null;
  /** A claim to explain. It is asked first in that round. */
  focus?: string | null;
}

/** A question that was retried: the average score of attempt 1 and attempt 2. */
export interface ReportRetry {
  question: string;
  first: number;
  second: number;
  change: number;
}

export interface Report {
  id: string;
  round: string;
  difficulty: string;
  status: 'completed' | 'abandoned';
  endedAt: string | null;
  asked: number;
  answered: number;
  overall: number | null;
  headline: string;
  summary: string;
  claimsTotal: number;
  claimsDefended: number;
  claims: ReportClaim[];
  topics: ReportTopic[];
  strengths: string[];
  weaknesses: string[];
  nextSteps: ReportStep[];
  retries: ReportRetry[];
}

export function fetchReport(id: string) {
  return api<Report>(`/sessions/${id}/report`);
}
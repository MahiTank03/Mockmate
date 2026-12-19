import { api } from './client';

export type JdStatus = 'strong' | 'needs_practice' | 'missing';

export interface JdRow {
  skill: string;
  status: JdStatus;
  why: string;
}

export interface JdResult {
  resumeSkills: string[];
  jobSkills: string[];
  rows: JdRow[];
  strong: number;
  needsPractice: number;
  missing: number;
}

/** The same limits as the server, so the button can wait until the text is long enough. */
export const JD_MIN = 50;
export const JD_MAX = 6000;

export function matchJd(text: string) {
  return api<JdResult>('/jd/match', { method: 'POST', body: { text } });
}
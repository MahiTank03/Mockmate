import { api } from './client';

export interface Claim {
  id: string;
  text: string;
  kind: 'skill' | 'project' | 'achievement';
  projectName: string | null;
}

export function fetchClaims(resumeId: string) {
  return api<Claim[]>(`/resumes/${resumeId}/claims`);
}

export function makeClaims(resumeId: string) {
  return api<Claim[]>(`/resumes/${resumeId}/claims`, { method: 'POST' });
}

export function deleteClaim(id: string) {
  return api<void>(`/claims/${id}`, { method: 'DELETE' });
}
import { api } from './client';
import type { Me } from './auth';

export function setResearchConsent(enabled: boolean) {
  return api<Me>('/me/research', { method: 'PUT', body: { enabled } });
}

export function changePassword(currentPassword: string, newPassword: string) {
  return api<void>('/me/password', { method: 'PUT', body: { currentPassword, newPassword } });
}

export function deleteResume(id: string) {
  return api<void>(`/resumes/${encodeURIComponent(id)}`, { method: 'DELETE' });
}

export function deleteAllSessions() {
  return api<void>('/sessions', { method: 'DELETE' });
}

export function deleteSession(id: string) {
  return api<void>(`/sessions/${encodeURIComponent(id)}`, { method: 'DELETE' });
}

/** The password is sent in the body, not the address, so it never lands in a log. */
export function deleteAccount(password: string) {
  return api<void>('/me', { method: 'DELETE', body: { password } });
}
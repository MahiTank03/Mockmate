import { api } from './client';

export interface RegisterResponse {
  id: string;
  email: string;
}

/** Who is logged in, as returned by GET /me and POST /auth/login. */
export interface Me {
  id: string;
  email: string;
  displayName: string | null;
  role: string;
  targetRole: string | null;
  difficulty: string;
  onboardingStep: number;
}

export function register(email: string, password: string, acceptTerms: boolean) {
  return api<RegisterResponse>('/auth/register', {
    method: 'POST',
    body: { email: email.trim(), password, acceptTerms },
  });
}

export function login(email: string, password: string) {
  return api<Me>('/auth/login', { method: 'POST', body: { email: email.trim(), password } });
}

export function logout() {
  return api<void>('/auth/logout', { method: 'POST' });
}

export function fetchMe() {
  return api<Me>('/me');
}
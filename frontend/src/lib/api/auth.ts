import { api } from './client';

export interface RegisterResponse {
  id: string;
  email: string;
}

/** Onboarding is finished when the backend says step 4. */
export const ONBOARDING_DONE = 4;

/** Who is logged in, as returned by GET /me and POST /auth/login. */
export interface Me {
  id: string;
  email: string;
  displayName: string | null;
  role: string;
  targetRole: string | null;
  experienceLevel: string | null;
  difficulty: string;
  onboardingStep: number;
  aiConsentGiven: boolean;
  researchConsent: boolean;
}

export interface ProfileInput {
  displayName: string;
  targetRole: string;
  experienceLevel: string;
  difficulty: string;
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

export function updateProfile(input: ProfileInput) {
  return api<Me>('/me', {
    method: 'PUT',
    body: {
      displayName: input.displayName.trim(),
      targetRole: input.targetRole.trim(),
      experienceLevel: input.experienceLevel,
      difficulty: input.difficulty,
    },
  });
}

export function giveConsent(aiProcessing: boolean, researchConsent: boolean) {
  return api<Me>('/me/consent', { method: 'POST', body: { aiProcessing, researchConsent } });
}

export function finishOnboarding() {
  return api<Me>('/me/onboarding/finish', { method: 'POST' });
}
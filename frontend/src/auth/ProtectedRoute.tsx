import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { ONBOARDING_DONE } from '../lib/api/auth';
import { useAuth } from './AuthContext';

interface Props {
  children: ReactNode;
  /** Only the onboarding page itself sets this. */
  allowIncompleteOnboarding?: boolean;
}

/** Wrap any screen that needs a login. Logged-out visitors go to /login; new users finish onboarding first. */
export function ProtectedRoute({ children, allowIncompleteOnboarding = false }: Props) {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) {
    return <div className="grid min-h-screen place-items-center text-ink-secondary">Loading...</div>;
  }
  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  if (!allowIncompleteOnboarding && user.onboardingStep < ONBOARDING_DONE) {
    return <Navigate to="/onboarding" replace />;
  }
  return <>{children}</>;
}
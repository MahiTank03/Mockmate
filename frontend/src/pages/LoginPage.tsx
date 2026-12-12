import { ArrowRight, Eye, EyeOff, Lock, Mail, Sparkles } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { AuthLayout } from '../components/auth/AuthLayout';
import { Button } from '../components/ui/Button';
import { TextField } from '../components/ui/TextField';
import { ApiError } from '../lib/api/client';
import { validateEmail } from '../lib/validation';

export default function LoginPage() {
  const { user, login } = useAuth();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from ?? '/dashboard';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [touched, setTouched] = useState<Record<string, boolean>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  // Already logged in (or just logged in): go to where the person was heading.
  if (user) return <Navigate to={from} replace />;

  const emailError = touched.email ? validateEmail(email) : null;
  const passwordError = touched.password && !password ? 'Enter your password.' : null;

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTouched({ email: true, password: true });
    if (validateEmail(email) || !password) return;

    setSubmitting(true);
    setFormError(null);
    try {
      await login(email, password); // on success `user` is set and the redirect above runs
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Something went wrong. Try again.');
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout>
      <form
        onSubmit={onSubmit}
        noValidate
        className="w-full max-w-[460px] rounded-xl border border-primary/30 bg-surface p-8"
      >
        <span className="mx-auto grid size-14 place-items-center rounded-lg bg-primary text-primary-on">
          <Sparkles className="size-6" aria-hidden />
        </span>
        <h2 className="mt-6 text-center text-4xl font-medium tracking-heading">Welcome back</h2>
        <p className="mt-2 text-center text-ink-secondary">Log in to keep practising.</p>

        <TextField
          id="email"
          label="Email address"
          type="email"
          autoComplete="email"
          placeholder="Enter your email id"
          icon={<Mail className="size-4" />}
          value={email}
          error={emailError}
          onChange={(e) => { setEmail(e.target.value); setFormError(null); }}
          onBlur={() => setTouched((t) => ({ ...t, email: true }))}
          className="mt-8"
        />

        <TextField
          id="password"
          label="Password"
          type={showPassword ? 'text' : 'password'}
          autoComplete="current-password"
          placeholder="Enter your password"
          icon={<Lock className="size-4" />}
          value={password}
          error={passwordError}
          onChange={(e) => { setPassword(e.target.value); setFormError(null); }}
          onBlur={() => setTouched((t) => ({ ...t, password: true }))}
          trailing={
            <button
              type="button"
              onClick={() => setShowPassword((s) => !s)}
              aria-label={showPassword ? 'Hide password' : 'Show password'}
              className="text-ink-muted hover:text-ink"
            >
              {showPassword ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
            </button>
          }
          className="mt-6"
        />

        {formError && (
          <p role="alert" className="mt-5 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
            {formError}
          </p>
        )}

        <Button type="submit" size="lg" loading={submitting} className="mt-6 w-full">
          <span className="flex w-full items-center justify-between">
            Log in
            <ArrowRight className="size-4" aria-hidden />
          </span>
        </Button>

        <p className="mt-8 text-center text-ink-secondary">
          Don’t have an account?{' '}
          <Link to="/signup" className="font-semibold text-primary hover:text-primary-hover">Sign up</Link>
        </p>
      </form>
    </AuthLayout>
  );
}
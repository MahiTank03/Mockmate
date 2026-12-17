import { CheckCircle2, Eye, EyeOff, Lock, Mail } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { AuthLayout } from '../components/auth/AuthLayout';
import { Button } from '../components/ui/Button';
import { TextField } from '../components/ui/TextField';
import { register } from '../lib/api/auth';
import { ApiError } from '../lib/api/client';
import { validateEmail, validatePassword } from '../lib/validation';

type Field = 'email' | 'password' | 'acceptTerms';

export default function SignupPage() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [accepted, setAccepted] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [touched, setTouched] = useState<Record<string, boolean>>({});
  const [serverErrors, setServerErrors] = useState<Partial<Record<Field, string>>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [createdEmail, setCreatedEmail] = useState<string | null>(null);

  // A server message wins; otherwise show our own check once the person has left the field.
  const emailError = serverErrors.email ?? (touched.email ? validateEmail(email) : null);
  const passwordError = serverErrors.password ?? (touched.password ? validatePassword(password) : null);
  const termsError = serverErrors.acceptTerms ?? (touched.acceptTerms && !accepted
    ? "Confirm you're 18 or older and accept the privacy notice." : null);

  function clearServerError(field: Field) {
    setServerErrors((prev) => ({ ...prev, [field]: undefined }));
    setFormError(null);
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTouched({ email: true, password: true, acceptTerms: true });
    if (validateEmail(email) || validatePassword(password) || !accepted) return;

    setSubmitting(true);
    setFormError(null);
    try {
      const created = await register(email, password, accepted);
      setCreatedEmail(created.email);
    } catch (err) {
      if (err instanceof ApiError && (err.field === 'email' || err.field === 'password' || err.field === 'acceptTerms')) {
        setServerErrors({ [err.field]: err.message });
      } else {
        setFormError(err instanceof ApiError ? err.message : 'Something went wrong. Try again.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  if (createdEmail) {
    return (
      <AuthLayout>
        <div className="w-full max-w-[460px] rounded-xl border border-violet/30 bg-surface p-8 text-center">
          <CheckCircle2 className="mx-auto size-12 text-success" aria-hidden />
          <h2 className="mt-4 text-3xl font-semibold tracking-heading">Account created</h2>
          <p className="mt-2 text-ink-secondary">
            You’re signed up as <span className="font-medium text-ink">{createdEmail}</span>.
          </p>
          <Link to="/login" className="mt-6 inline-block font-semibold text-primary hover:text-primary-hover">
            Continue to log in
          </Link>
        </div>
      </AuthLayout>
    );
  }

  return (
    <AuthLayout>
      <form
        onSubmit={onSubmit}
        noValidate
        className="w-full max-w-[460px] rounded-xl border border-violet/30 bg-surface p-8"
      >
        <h2 className="text-4xl font-medium tracking-heading">Create your account</h2>
        <p className="mt-2 text-ink-secondary">Takes a minute. Your first interview is next.</p>

                <TextField
          id="email"
          label="Email address"
          type="email"
          autoComplete="email"
          placeholder="Enter your email id"
          icon={<Mail className="size-4" />}
          value={email}
          error={emailError}
          onChange={(e) => { setEmail(e.target.value); clearServerError('email'); }}
          onBlur={() => setTouched((t) => ({ ...t, email: true }))}
          className="mt-8"
        />

        <TextField
          id="password"
          label="Password"
          type={showPassword ? 'text' : 'password'}
          autoComplete="new-password"
          placeholder="At least 10 characters"
          icon={<Lock className="size-4" />}
          helper="Use a long phrase. No special characters required."
          value={password}
          error={passwordError}
          onChange={(e) => { setPassword(e.target.value); clearServerError('password'); }}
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

        <div className="mt-5">
          <label className="flex cursor-pointer items-start gap-3 text-[15px] text-ink-secondary">
            <input
              type="checkbox"
              checked={accepted}
              onChange={(e) => { setAccepted(e.target.checked); clearServerError('acceptTerms'); }}
              onBlur={() => setTouched((t) => ({ ...t, acceptTerms: true }))}
              aria-invalid={termsError ? true : undefined}
              className="mt-0.5 size-5 shrink-0 accent-primary"
            />
            <span>
              I’m 18 or older and I accept the{' '}
              <a href="/privacy" target="_blank" rel="noreferrer" className="text-primary hover:text-primary-hover">privacy notice</a>.
            </span>
          </label>
          {termsError && <p role="alert" className="mt-2 text-sm text-danger">{termsError}</p>}
        </div>

        {formError && (
          <p role="alert" className="mt-5 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
            {formError}
          </p>
        )}

        <Button type="submit" size="lg" loading={submitting} className="mt-6 w-full">
          Create account
        </Button>

        <p className="mt-6 text-center text-ink-secondary">
          Already have an account?{' '}
          <Link to="/login" className="font-semibold text-primary hover:text-primary-hover">Log in</Link>
        </p>
      </form>
    </AuthLayout>
  );
}
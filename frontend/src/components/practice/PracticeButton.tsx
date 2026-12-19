import { useState } from 'react';
import type { ReactNode } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ApiError } from '../../lib/api/client';
import { createSession, fetchToday } from '../../lib/api/sessions';
import { Button } from '../ui/Button';

interface Props {
  round: string;
  /** Skills or claims to ask about first. Leave out for a normal round. */
  focus?: string[];
  children: ReactNode;
  size?: 'sm' | 'md' | 'lg';
  variant?: 'primary' | 'secondary';
  /** Class for the wrapper, for example "mt-4 self-start". */
  className?: string;
}

/** Starts a session for a round (and an optional focus), then opens it. Errors show under the button. */
export function PracticeButton({ round, focus, children, size = 'sm', variant = 'secondary', className = '' }: Props) {
  const navigate = useNavigate();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<{ code: string; message: string } | null>(null);

  async function start() {
    setBusy(true);
    setError(null);
    try {
      // The profile difficulty is the same one the Practice page starts with.
      const today = await fetchToday();
      const created = await createSession(round, today.difficulty, focus);
      navigate(`/session/${created.id}`);
    } catch (err) {
      setError(
        err instanceof ApiError
          ? { code: err.code, message: err.message }
          : { code: 'unknown', message: 'Something went wrong. Try again.' },
      );
      setBusy(false);
    }
  }

  return (
    <div className={className}>
      <Button variant={variant} size={size} loading={busy} onClick={() => void start()}>
        {children}
      </Button>
      {error && (
        <p role="alert" className="mt-2 text-sm text-danger">
          {error.message}
          {error.code === 'resume_not_confirmed' && (
            <>
              {' '}
              <Link to="/resume" className="font-semibold underline">
                Go to your resume
              </Link>
            </>
          )}
        </p>
      )}
    </div>
  );
}
import { useState } from 'react';
import type { FormEvent, ReactNode } from 'react';
import { ApiError } from '../../lib/api/client';
import { Button } from './Button';
import { Modal } from './Modal';
import { TextField } from './TextField';

interface Props {
  title: string;
  confirmLabel: string;
  /** Ask for the password before the action runs. */
  requirePassword?: boolean;
  /** Does the work. Throw to show an error. The caller closes the dialog when it succeeds. */
  onConfirm: (password: string) => Promise<void>;
  onClose: () => void;
  /** What will be removed, in plain words. */
  children: ReactNode;
}

export function ConfirmDialog({ title, confirmLabel, requirePassword = false, onConfirm, onClose, children }: Props) {
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (requirePassword && !password) {
      setError('Enter your password to continue.');
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await onConfirm(password);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Something went wrong. Try again.');
      setBusy(false);
    }
  }

  return (
    <Modal title={title} onClose={onClose} busy={busy}>
      <form onSubmit={(e) => void submit(e)} noValidate>
        <div className="mt-3 space-y-3 text-sm leading-relaxed text-ink-secondary">{children}</div>

        {requirePassword && (
          <TextField
            id="confirm-password"
            label="Your password"
            type="password"
            autoComplete="current-password"
            value={password}
            data-autofocus="true"
            onChange={(e) => {
              setPassword(e.target.value);
              setError(null);
            }}
            className="mt-5"
          />
        )}

        {error && (
          <p role="alert" className="mt-4 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
            {error}
          </p>
        )}

        <div className="mt-6 flex justify-end gap-3">
          <Button
            type="button"
            variant="secondary"
            onClick={onClose}
            disabled={busy}
            data-autofocus={requirePassword ? undefined : 'true'}
          >
            Cancel
          </Button>
          <button
            type="submit"
            disabled={busy}
            className="inline-flex h-10 items-center justify-center gap-2 rounded-sm bg-danger px-4 text-[15px] font-semibold text-primary-on transition-opacity hover:opacity-90 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {busy && (
              <span
                className="size-4 animate-spin rounded-full border-2 border-current border-t-transparent"
                aria-hidden
              />
            )}
            {confirmLabel}
          </button>
        </div>
      </form>
    </Modal>
  );
}
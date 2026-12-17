import { useState } from 'react';
import type { FormEvent } from 'react';
import { ApiError } from '../../lib/api/client';
import { changePassword } from '../../lib/api/data';
import { Button } from '../ui/Button';
import { Modal } from '../ui/Modal';
import { TextField } from '../ui/TextField';

interface Errors {
  current?: string;
  next?: string;
  form?: string;
}

export function ChangePasswordDialog({ onClose, onChanged }: { onClose: () => void; onChanged: () => void }) {
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [errors, setErrors] = useState<Errors>({});
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found: Errors = {};
    if (!current) found.current = 'Enter your current password.';
    if (!next) found.next = 'Enter a new password.';
    if (found.current || found.next) {
      setErrors(found);
      return;
    }
    setBusy(true);
    setErrors({});
    try {
      await changePassword(current, next);
      onChanged();
    } catch (err) {
      if (err instanceof ApiError && err.field === 'currentPassword') setErrors({ current: err.message });
      else if (err instanceof ApiError && err.field === 'newPassword') setErrors({ next: err.message });
      else setErrors({ form: err instanceof ApiError ? err.message : 'Something went wrong. Try again.' });
      setBusy(false);
    }
  }

  return (
    <Modal title="Change password" onClose={onClose} busy={busy}>
      <form onSubmit={(e) => void submit(e)} noValidate>
        <TextField
          id="current-password"
          label="Current password"
          type="password"
          autoComplete="current-password"
          value={current}
          error={errors.current}
          data-autofocus="true"
          onChange={(e) => setCurrent(e.target.value)}
          className="mt-5"
        />
        <TextField
          id="new-password"
          label="New password"
          type="password"
          autoComplete="new-password"
          helper="Use a long phrase. No special characters required."
          value={next}
          error={errors.next}
          onChange={(e) => setNext(e.target.value)}
          className="mt-5"
        />

        {errors.form && (
          <p role="alert" className="mt-4 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
            {errors.form}
          </p>
        )}

        <div className="mt-6 flex justify-end gap-3">
          <Button type="button" variant="secondary" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
          <Button type="submit" loading={busy}>
            Change password
          </Button>
        </div>
      </form>
    </Modal>
  );
}
import { Lock } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { useAuth } from '../../auth/AuthContext';
import { updateProfile } from '../../lib/api/auth';
import type { Me } from '../../lib/api/auth';
import { ApiError } from '../../lib/api/client';
import { Button } from '../ui/Button';
import { RoleSuggestions } from '../ui/RoleSuggestions';
import { TextField } from '../ui/TextField';
import { ChangePasswordDialog } from './ChangePasswordDialog';

const DIFFICULTIES = [
  { value: 'beginner', label: 'Beginner' },
  { value: 'intermediate', label: 'Intermediate' },
  { value: 'advanced', label: 'Advanced' },
];

export function ProfileCard() {
  const { user } = useAuth();
  return user ? <ProfileForm user={user} /> : null;
}

function ProfileForm({ user }: { user: Me }) {
  const { updateUser } = useAuth();
  const [role, setRole] = useState(user.targetRole ?? '');
  const [difficulty, setDifficulty] = useState(user.difficulty);
  const [touched, setTouched] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [passwordOpen, setPasswordOpen] = useState(false);

  const dirty = role.trim() !== (user.targetRole ?? '') || difficulty !== user.difficulty;
  const roleError = touched && !role.trim() ? 'Enter your target role.' : null;

  async function save(e: FormEvent) {
    e.preventDefault();
    setTouched(true);
    if (!role.trim()) return;
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const me = await updateProfile({
        displayName: user.displayName ?? '',
        targetRole: role,
        experienceLevel: user.experienceLevel ?? 'student',
        difficulty,
      });
      updateUser(me);
      setRole(me.targetRole ?? '');
      setDifficulty(me.difficulty);
      setNotice('Saved.');
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Something went wrong. Try again.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <section aria-labelledby="profile-heading" className="rounded-2xl border border-line bg-surface p-6">
      <h2 id="profile-heading" className="text-xl font-medium">
        Profile
      </h2>

      <form onSubmit={(e) => void save(e)} noValidate>
        <RoleSuggestions />
        <TextField
          id="target-role"
          list="target-role-options"
          autoComplete="off"
          label="Target role"
          value={role}
          maxLength={80}
          error={roleError}
          onChange={(e) => {
            setRole(e.target.value);
            setNotice(null);
          }}
          onBlur={() => setTouched(true)}
          className="mt-6"
        />

        <div className="mt-5 opacity-70">
          <TextField
            id="email"
            label="Email"
            value={user.email}
            readOnly
            disabled
            icon={<Lock className="size-4" />}
            helper="Email can't be changed here."
          />
        </div>

        <div className="mt-5">
          <label htmlFor="difficulty" className="mb-2 block text-sm font-medium text-ink">
            Difficulty
          </label>
          <select
            id="difficulty"
            value={difficulty}
            onChange={(e) => {
              setDifficulty(e.target.value);
              setNotice(null);
            }}
            className="h-12 w-full rounded-md border border-line-strong bg-surface-raised px-4 text-[15px] text-ink transition-colors focus:border-primary"
          >
            {DIFFICULTIES.map((d) => (
              <option key={d.value} value={d.value}>
                {d.label}
              </option>
            ))}
          </select>
        </div>

        {error && (
          <p role="alert" className="mt-5 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
            {error}
          </p>
        )}
        {notice && (
          <p role="status" className="mt-5 text-sm text-success">
            {notice}
          </p>
        )}

        <div className="mt-6 flex flex-wrap gap-3">
          <Button type="submit" loading={saving} disabled={!dirty}>
            Save changes
          </Button>
          <Button type="button" variant="secondary" onClick={() => setPasswordOpen(true)}>
            Change password
          </Button>
        </div>
      </form>

      {passwordOpen && (
        <ChangePasswordDialog
          onClose={() => setPasswordOpen(false)}
          onChanged={() => {
            setPasswordOpen(false);
            setError(null);
            setNotice('Password changed.');
          }}
        />
      )}
    </section>
  );
}
import { useState } from 'react';
import { useAuth } from '../../auth/AuthContext';
import { ApiError } from '../../lib/api/client';
import { setResearchConsent } from '../../lib/api/data';

export function PrivacyCard() {
  const { user, updateUser } = useAuth();
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!user) return null;
  const on = user.researchConsent;

  async function toggle() {
    setSaving(true);
    setError(null);
    try {
      updateUser(await setResearchConsent(!on));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Something went wrong. Try again.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <section aria-labelledby="privacy-heading" className="rounded-2xl border border-line bg-surface p-6">
      <h2 id="privacy-heading" className="text-xl font-medium">
        Privacy
      </h2>
      <p className="mt-4 leading-relaxed text-ink-secondary">
        We store your resume, answers and scores so you can track progress. An external AI provider reads resume and
        answer text to score it. We never sell your data. You can delete any of it in the Danger zone below. <a href="/privacy" className="text-primary underline">Read the privacy notice</a>.
      </p>

      <div className="mt-6 flex items-start justify-between gap-4 border-t border-line pt-6">
        <div>
          <p id="research-label" className="font-medium">
            Share anonymised answers for research
          </p>
          <p className="mt-1 text-sm text-ink-secondary">Optional. Names and colleges are removed.</p>
        </div>
        <button
          type="button"
          role="switch"
          aria-checked={on}
          aria-labelledby="research-label"
          disabled={saving}
          onClick={() => void toggle()}
          className={`relative h-6 w-11 shrink-0 rounded-full border transition-colors disabled:opacity-50 ${
            on ? 'border-primary bg-primary' : 'border-line-strong bg-surface-raised'
          }`}
        >
          <span
            aria-hidden
            className={`absolute top-0.5 size-4 rounded-full transition-all ${
              on ? 'left-[24px] bg-primary-on' : 'left-0.5 bg-ink-secondary'
            }`}
          />
        </button>
      </div>

      {error && (
        <p role="alert" className="mt-4 text-sm text-danger">
          {error}
        </p>
      )}
    </section>
  );
}
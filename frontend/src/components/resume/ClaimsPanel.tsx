import { Flag, Trash2 } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { deleteClaim, fetchClaims, makeClaims } from '../../lib/api/claims';
import type { Claim } from '../../lib/api/claims';
import { Button } from '../ui/Button';

interface Props {
  resumeId: string;
  confirmed: boolean;
  fresh: boolean;
}

export function ClaimsPanel({ resumeId, confirmed, fresh }: Props) {
  const [claims, setClaims] = useState<Claim[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const started = useRef(false);

  const load = useCallback(
    async (make: boolean) => {
      setBusy(true);
      setError(null);
      try {
        setClaims(await (make ? makeClaims(resumeId) : fetchClaims(resumeId)));
      } catch {
        setError("We couldn't load your claims.");
      } finally {
        setBusy(false);
      }
    },
    [resumeId],
  );

  useEffect(() => {
    if (!confirmed || started.current) return;
    started.current = true;
    void load(fresh);
  }, [confirmed, fresh, load]);

  async function remove(id: string) {
    setError(null);
    try {
      await deleteClaim(id);
      setClaims((list) => list.filter((c) => c.id !== id));
    } catch {
      setError("We couldn't delete that claim.");
    }
  }

  return (
    <aside className="h-fit rounded-xl border border-primary/30 bg-surface p-6 lg:sticky lg:top-24 lg:max-h-[calc(100vh-7rem)] lg:overflow-y-auto lg:overscroll-contain">
      <h2 className="text-lg font-semibold tracking-heading">Claims to be tested</h2>

      {!confirmed && (
        <p className="mt-4 flex items-start gap-3 text-sm leading-relaxed text-ink-secondary">
          <Flag className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden />
          After you confirm your resume, the claims an interviewer could test are listed here.
        </p>
      )}

      {confirmed && busy && (
        <p role="status" className="mt-4 text-sm text-ink-secondary">
          Finding your claims...
        </p>
      )}

      {error && (
        <p role="alert" className="mt-4 text-sm text-danger">
          {error}
        </p>
      )}

      {confirmed && !busy && claims.length === 0 && (
        <Button variant="secondary" size="sm" className="mt-4" onClick={() => void load(true)}>
          Find my claims
        </Button>
      )}

      {confirmed && !busy && claims.length > 0 && (
        <ul className="mt-4 space-y-3">
          {claims.map((claim) => (
            <li key={claim.id} className="flex items-start gap-3 rounded-lg border border-line bg-surface-raised p-3">
              <div className="min-w-0 flex-1">
                <p className="text-sm text-ink">{claim.text}</p>
                <span className="mt-2 inline-block rounded-full border border-primary/40 px-2 py-0.5 text-xs capitalize text-primary">
                  {claim.kind}
                </span>
              </div>
              <button
                type="button"
                aria-label={`Delete claim: ${claim.text}`}
                onClick={() => void remove(claim.id)}
                className="text-ink-secondary hover:text-danger"
              >
                <Trash2 className="size-4" aria-hidden />
              </button>
            </li>
          ))}
        </ul>
      )}
    </aside>
  );
}
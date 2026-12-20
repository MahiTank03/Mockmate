import { ArrowRight } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fetchActive } from '../../lib/api/history';
import type { ActiveSession } from '../../lib/api/history';
import { roundNames } from '../../lib/rounds';

export function ActiveSessionBanner() {
  const [active, setActive] = useState<ActiveSession | null>(null);

  useEffect(() => {
    let live = true;
    fetchActive()
      .then((r) => live && setActive(r.session))
      .catch(() => undefined);
    return () => {
      live = false;
    };
  }, []);

  if (!active) return null;
  return (
    // The outer box opens smoothly, so the cards below slide down instead of jumping.
    <div className="overflow-hidden motion-safe:animate-reveal">
      <section
        aria-label="Interview in progress"
        className="mt-6 flex flex-wrap items-center justify-between gap-4 rounded-xl border border-warning/40 bg-warning/5 p-5"
      >
        <div>
          <p className="font-semibold">You have an interview in progress</p>
          <p className="mt-1 text-sm capitalize text-ink-secondary">
            {roundNames[active.round] ?? active.round} · {active.difficulty}
          </p>
        </div>
        <Link to={`/session/${active.id}`} className="inline-flex items-center gap-2 font-semibold text-primary hover:underline">
          Resume interview
          <ArrowRight className="size-4" aria-hidden />
        </Link>
      </section>
    </div>
  );
}
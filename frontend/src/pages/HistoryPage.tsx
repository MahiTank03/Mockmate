import { ArrowRight, Trash2 } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { arrowSlide, primaryLink } from '../components/landing/landingStyles';
import { DeleteSessionDialog } from '../components/sessions/DeleteSessionDialog';
import { Button } from '../components/ui/Button';
import { fetchHistory } from '../lib/api/history';
import type { HistoryResult } from '../lib/api/history';
import { roundNames } from '../lib/rounds';

const roundOptions = [
  { value: '', label: 'All rounds' },
  { value: 'hr', label: 'HR' },
  { value: 'technical', label: 'Technical' },
  { value: 'project', label: 'Project deep-dive' },
  { value: 'dsa', label: 'DSA discussion' },
];

const timeOptions = [
  { value: 0, label: 'All time' },
  { value: 7, label: 'Last 7 days' },
  { value: 30, label: 'Last 30 days' },
  { value: 90, label: 'Last 90 days' },
];

const selectClass =
  'h-11 rounded-md border border-line-strong bg-surface px-4 text-sm text-ink transition-colors hover:border-primary/50';

function dateOf(iso: string): string {
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? '—' : d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
}

interface Loaded {
  key: string;
  data: HistoryResult | null;
  failed: boolean;
}

export default function HistoryPage() {
  const [round, setRound] = useState('');
  const [days, setDays] = useState(0);
  const [page, setPage] = useState(1);
  const [version, setVersion] = useState(0);
  const [deleting, setDeleting] = useState<string | null>(null);
  const [loaded, setLoaded] = useState<Loaded>({ key: '', data: null, failed: false });

  const key = `${round}|${days}|${page}|${version}`;
  useEffect(() => {
    let live = true;
    fetchHistory({ round, days, page })
      .then((data) => live && setLoaded({ key, data, failed: false }))
      .catch(() => live && setLoaded({ key, data: null, failed: true }));
    return () => {
      live = false;
    };
  }, [key, round, days, page]);

  const loading = loaded.key !== key;
  const data = loaded.data;
  const filtered = round !== '' || days !== 0;
  const pages = data ? Math.max(1, Math.ceil(data.total / data.pageSize)) : 1;

  function clearFilters() {
    setRound('');
    setDays(0);
    setPage(1);
  }

  function afterDelete() {
    setDeleting(null);
    // Removing the only row on a later page would leave it empty, so step back.
    if (data && data.sessions.length === 1 && page > 1) setPage(page - 1);
    setVersion((v) => v + 1);
  }

  return (
    <div>
      <div className="flex flex-wrap items-end justify-between gap-5 motion-safe:animate-fade-up">
        <div>
          <h1 className="text-4xl font-medium tracking-heading sm:text-[40px]">Past sessions</h1>
          <p className="mt-2 text-ink-secondary">
            {data ? `${data.total} ${data.total === 1 ? 'session' : 'sessions'} · newest first` : 'Loading your sessions…'}
          </p>
        </div>
        <div className="flex flex-wrap gap-3">
          <select
            aria-label="Filter by round"
            value={round}
            onChange={(e) => {
              setRound(e.target.value);
              setPage(1);
            }}
            className={selectClass}
          >
            {roundOptions.map((o) => (
              <option key={o.value} value={o.value}>
                {o.label}
              </option>
            ))}
          </select>
          <select
            aria-label="Filter by time"
            value={days}
            onChange={(e) => {
              setDays(Number(e.target.value));
              setPage(1);
            }}
            className={selectClass}
          >
            {timeOptions.map((o) => (
              <option key={o.value} value={o.value}>
                {o.label}
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="mt-8">
        {!loading && loaded.failed ? (
          <p role="alert" className="rounded-2xl border border-line bg-surface p-6 text-ink-secondary">
            We couldn&rsquo;t load your sessions. Refresh to try again.
          </p>
        ) : !data ? (
          <div role="status" aria-label="Loading your sessions" className="space-y-3">
            <div className="h-16 rounded-2xl border border-line bg-surface motion-safe:animate-pulse" />
            <div className="h-16 rounded-2xl border border-line bg-surface motion-safe:animate-pulse" />
            <div className="h-16 rounded-2xl border border-line bg-surface motion-safe:animate-pulse" />
          </div>
        ) : data.sessions.length === 0 ? (
          <div className="rounded-2xl border border-line bg-surface p-10 text-center">
            <p className="text-xl font-medium">{filtered ? 'No sessions match these filters' : 'No sessions yet'}</p>
            <p className="mt-2 text-ink-secondary">
              {filtered ? 'Try a different round or time range.' : 'Finish your first interview and it will show up here.'}
            </p>
            <div className="mt-6 flex justify-center">
              {filtered ? (
                <Button variant="secondary" onClick={clearFilters}>
                  Clear filters
                </Button>
              ) : (
                <Link to="/practice" className={primaryLink}>
                  Start your first interview
                  <ArrowRight className={arrowSlide} aria-hidden />
                </Link>
              )}
            </div>
          </div>
        ) : (
          <div aria-busy={loading} className={loading ? 'opacity-60 transition-opacity' : 'transition-opacity'}>
            <div className="overflow-x-auto rounded-2xl border border-line bg-surface">
              <table className="w-full min-w-[480px] sm:min-w-[640px] text-left text-sm">
                <caption className="sr-only">Your past sessions, newest first</caption>
                <thead className="bg-surface-raised text-ink-secondary">
                  <tr>
                    <th scope="col" className="px-3 py-3 font-normal sm:px-6 sm:py-4">Date</th>
                    <th scope="col" className="px-3 py-3 font-normal sm:px-6 sm:py-4">Round</th>
                    <th scope="col" className="px-3 py-3 font-normal sm:px-6 sm:py-4">Overall</th>
                    <th scope="col" className="px-3 py-3 font-normal sm:px-6 sm:py-4">Claims defended</th>
                    <th scope="col" className="px-3 py-3 font-normal sm:px-6 sm:py-4">
                      <span className="sr-only">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {data.sessions.map((s) => (
                    <tr key={s.id} className="border-t border-line transition-colors hover:bg-surface-raised/60">
                      <td className="px-3 py-4 sm:px-6 sm:py-5">{dateOf(s.startedAt)}</td>
                      <td className="px-3 py-4 sm:px-6 sm:py-5">
                        <span className="rounded-full border border-line-strong px-3 py-1">
                          {roundNames[s.round] ?? s.round}
                        </span>
                        {s.status === 'abandoned' && <span className="ml-2 text-xs text-ink-secondary">Abandoned</span>}
                      </td>
                      <td className="px-3 py-4 sm:px-6 sm:py-5 font-mono">{s.overall === null ? '—' : s.overall.toFixed(1)}</td>
                      <td className="px-3 py-4 sm:px-6 sm:py-5 font-mono">
                        {s.claimsTested > 0 ? `${s.claimsDefended} / ${s.claimsTested}` : '—'}
                      </td>
                      <td className="px-3 py-4 sm:px-6 sm:py-5">
                        <div className="flex items-center justify-end gap-4">
                          <Link to={`/session/${s.id}/report`} className="font-medium text-primary hover:underline">
                            Open report
                          </Link>
                          <button
                            type="button"
                            aria-label={`Delete ${roundNames[s.round] ?? s.round} session from ${dateOf(s.startedAt)}`}
                            onClick={() => setDeleting(s.id)}
                            className="grid size-9 place-items-center rounded-sm text-ink-secondary transition-colors hover:bg-danger/10 hover:text-danger"
                          >
                            <Trash2 className="size-4" aria-hidden />
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {pages > 1 && (
              <nav aria-label="Pages" className="mt-6 flex items-center justify-center gap-2">
                <Button variant="secondary" size="sm" disabled={page <= 1} onClick={() => setPage(page - 1)}>
                  Previous
                </Button>
                {pages <= 7 ? (
                  Array.from({ length: pages }, (_, i) => i + 1).map((n) => (
                    <button
                      key={n}
                      type="button"
                      aria-label={`Page ${n}`}
                      aria-current={n === page ? 'page' : undefined}
                      onClick={() => setPage(n)}
                      className={`grid size-9 place-items-center rounded-full border text-sm ${
                        n === page ? 'border-primary text-primary' : 'border-line-strong text-ink-secondary hover:text-ink'
                      }`}
                    >
                      {n}
                    </button>
                  ))
                ) : (
                  <span className="px-2 text-sm text-ink-secondary">
                    Page {page} of {pages}
                  </span>
                )}
                <Button variant="secondary" size="sm" disabled={page >= pages} onClick={() => setPage(page + 1)}>
                  Next
                </Button>
              </nav>
            )}
          </div>
        )}
      </div>

      {deleting && <DeleteSessionDialog id={deleting} onClose={() => setDeleting(null)} onDeleted={afterDelete} />}
    </div>
  );
}
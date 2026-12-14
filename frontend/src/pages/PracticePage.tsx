import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Button } from '../components/ui/Button';
import { Segmented } from '../components/ui/Segmented';
import { createSession, fetchToday } from '../lib/api/sessions';
import type { Today } from '../lib/api/sessions';

const rounds = [
  { id: 'hr', title: 'HR', text: 'Introductions and behaviour questions.' },
  { id: 'technical', title: 'Technical', text: 'Questions on your listed skills.' },
  { id: 'project', title: 'Project deep-dive', text: 'Design and trade-offs in your projects.' },
  { id: 'dsa', title: 'DSA discussion', text: 'Explain approach and complexity.' },
];

const levels = [
  { value: 'beginner', label: 'Beginner' },
  { value: 'intermediate', label: 'Intermediate' },
  { value: 'advanced', label: 'Advanced' },
];

export default function PracticePage() {
  const [today, setToday] = useState<Today | null>(null);
  const [round, setRound] = useState('project');
  const [level, setLevel] = useState('intermediate');
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState<string | null>(null);

  useEffect(() => {
    fetchToday()
      .then((t) => {
        setToday(t);
        setLevel(t.difficulty);
      })
      .catch(() => setMessage("We couldn't load this page. Refresh to try again."));
  }, []);

  async function start() {
    setBusy(true);
    setMessage(null);
    try {
      const created = await createSession(round, level);
      setToday((t) => (t ? { ...t, used: t.limit - created.remaining } : t));
      setMessage('Session created. The interview screen is our next step.');
    } catch (err) {
      setMessage(err instanceof Error ? err.message : 'Something went wrong. Try again.');
    } finally {
      setBusy(false);
    }
  }

  const left = today ? Math.max(0, today.limit - today.used) : 0;

  return (
    <div className="max-w-3xl">
      <h1 className="text-4xl font-medium tracking-heading">Choose a round</h1>
      <p className="mt-3 text-ink-secondary">Questions are built from your confirmed resume.</p>

      <div className="mt-8 grid gap-4 sm:grid-cols-2">
        {rounds.map((r) => (
          <button
            key={r.id}
            type="button"
            aria-pressed={round === r.id}
            onClick={() => setRound(r.id)}
            className={`rounded-xl border p-5 text-left transition-colors ${
              round === r.id ? 'border-primary bg-primary/10' : 'border-line bg-surface hover:border-primary/40'
            }`}
          >
            <span className="block text-lg font-semibold">{r.title}</span>
            <span className="mt-2 block text-sm text-ink-secondary">{r.text}</span>
          </button>
        ))}
      </div>

      <Segmented className="mt-8" legend="Difficulty" name="difficulty" value={level} options={levels} onChange={setLevel} />

      {today && !today.resumeReady && (
        <p className="mt-6 text-sm text-warning">
          <Link to="/resume" className="underline">
            Confirm your resume
          </Link>{' '}
          before you start.
        </p>
      )}

      <div className="mt-6 flex flex-wrap items-center gap-4">
        <Button size="lg" loading={busy} disabled={!today?.resumeReady || left === 0} onClick={() => void start()}>
          Start session
        </Button>
        {today && (
          <p className="text-sm text-ink-secondary">
            {left} of {today.limit} sessions left today
          </p>
        )}
      </div>

      {message && (
        <p role="status" className="mt-6 text-sm text-ink">
          {message}
        </p>
      )}
    </div>
  );
}
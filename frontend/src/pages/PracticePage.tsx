import { ArrowRight, Check, Code, GitBranch, Target, Users } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ActiveSessionBanner } from '../components/practice/ActiveSessionBanner';
import { Button } from '../components/ui/Button';
import { Segmented } from '../components/ui/Segmented';
import { createSession, fetchToday } from '../lib/api/sessions';
import type { Today } from '../lib/api/sessions';

const rounds = [
  { id: 'hr', title: 'HR', text: 'Introductions and behavioural questions', Icon: Users, tone: 'border-violet/40 bg-violet/10 text-violet' },
  { id: 'technical', title: 'Technical', text: 'OS, DBMS and OOP from your skills', Icon: Code, tone: 'border-primary/40 bg-primary/10 text-primary' },
  { id: 'project', title: 'Project deep-dive', text: 'Design, trade-offs and failure cases', Icon: GitBranch, tone: 'border-danger/40 bg-danger/10 text-danger' },
  { id: 'dsa', title: 'DSA discussion', text: 'Explain approach and complexity in words', Icon: Target, tone: 'border-success/40 bg-success/10 text-success' },
];

const levels = [
  { value: 'beginner', label: 'Beginner', topics: 8, hint: 'Beginner focuses on explaining what you built.' },
  { value: 'intermediate', label: 'Intermediate', topics: 9, hint: 'Intermediate expects trade-offs and failure cases.' },
  { value: 'advanced', label: 'Advanced', topics: 10, hint: 'Advanced expects deeper reasoning and alternatives.' },
];

export default function PracticePage() {
  const navigate = useNavigate();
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
      navigate(`/session/${created.id}`);
    } catch (err) {
      setMessage(err instanceof Error ? err.message : 'Something went wrong. Try again.');
      setBusy(false);
    }
  }

  const left = today ? Math.max(0, today.limit - today.used) : 0;
  const chosenRound = rounds.find((r) => r.id === round) ?? rounds[2];
  const chosenLevel = levels.find((l) => l.value === level) ?? levels[1];

  return (
    <div>
      <div className="motion-safe:animate-fade-up">
        <h1 className="text-4xl font-medium tracking-heading sm:text-[40px]">Choose a round</h1>
        <p className="mt-2 text-ink-secondary">Questions are built from your confirmed resume.</p>
      </div>

      <ActiveSessionBanner />

      <div className="mt-8 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {rounds.map(({ id, title, text, Icon, tone }, i) => {
          const selected = round === id;
          return (
            <div key={id} className="motion-safe:animate-fade-up" style={{ animationDelay: `${i * 90}ms` }}>
              <button
                type="button"
                aria-pressed={selected}
                onClick={() => setRound(id)}
                className={`group relative flex h-full min-h-[220px] w-full flex-col justify-between rounded-xl border p-6 text-left transition-all duration-300 motion-safe:hover:-translate-y-1 ${
                  selected
                    ? 'border-primary bg-gradient-to-b from-primary/15 to-primary/5 shadow-glow'
                    : 'border-line bg-surface hover:border-primary/40 hover:shadow-glow'
                }`}
              >
                {selected && (
                  <span className="absolute right-6 top-6 grid size-7 place-items-center rounded-full bg-primary text-primary-on">
                    <Check className="size-4" aria-hidden strokeWidth={3} />
                  </span>
                )}
                <span
                  className={`grid size-12 place-items-center rounded-md border transition-transform duration-300 group-hover:-rotate-6 group-hover:scale-110 ${tone}`}
                >
                  <Icon className="size-5" aria-hidden />
                </span>
                <span>
                  <span className="mt-8 block text-xl font-medium tracking-heading">{title}</span>
                  <span className="mt-2 block text-sm leading-relaxed text-ink-secondary">{text}</span>
                </span>
              </button>
            </div>
          );
        })}
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-2">
        <section className="rounded-xl border border-line bg-surface p-6">
          <Segmented
            legend="Difficulty"
            name="difficulty"
            value={level}
            options={levels}
            onChange={setLevel}
            helper={chosenLevel.hint}
          />
        </section>
        <section className="rounded-xl border border-line bg-surface p-6">
          <p className="text-sm font-medium">Job description</p>
          <p className="mt-2 text-sm leading-relaxed text-ink-secondary">
            Paste a job description to see which required skills your resume already covers.
          </p>
          <Link
            to="/jd"
            className="mt-4 inline-flex h-10 items-center rounded-sm border border-line-strong bg-surface px-4 text-[15px] font-semibold text-ink transition-colors hover:bg-surface-raised"
          >
            Match a job description
          </Link>
        </section>
      </div>

      <section className="mt-6 flex flex-wrap items-center justify-between gap-5 rounded-xl border border-primary/40 bg-surface p-7 shadow-glow">
        <div>
          <p className="text-3xl font-medium tracking-heading">About {chosenLevel.topics} questions</p>
          <p className="mt-1 text-sm text-ink-secondary">
            Plus follow-ups · {chosenRound.title} · {chosenLevel.label}
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-5">
          {today && (
            <p className="text-sm text-ink-secondary">
              {left} of {today.limit} daily sessions left
            </p>
          )}
          <Button size="lg" loading={busy} disabled={!today?.resumeReady || left === 0} onClick={() => void start()}>
            Start interview
            <ArrowRight className="size-4" aria-hidden />
          </Button>
        </div>
      </section>

      {today && !today.resumeReady && (
        <p className="mt-4 text-sm text-warning">
          <Link to="/resume" className="underline">
            Confirm your resume
          </Link>{' '}
          before you start.
        </p>
      )}
      {today && left === 0 && (
        <p className="mt-4 text-sm text-warning">
          You&rsquo;ve used today&rsquo;s {today.limit} sessions. More unlock at 12:00 AM tomorrow.
        </p>
      )}
      {message && (
        <p role="alert" className="mt-4 text-sm text-danger">
          {message}
        </p>
      )}
    </div>
  );
}
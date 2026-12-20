import { ArrowRight, BarChart3, Clock, Code, Flag, GitBranch, RefreshCw, Target } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { StatCard } from '../components/dashboard/StatCard';
import { TrendChart } from '../components/dashboard/TrendChart';
import { arrowSlide, primaryLink } from '../components/landing/landingStyles';
import { TopicBreakdown } from '../components/report/TopicBreakdown';
import { PracticeButton } from '../components/practice/PracticeButton';
import { fetchDashboard } from '../lib/api/dashboard';
import type { Dashboard } from '../lib/api/dashboard';
import { formatDelta } from '../lib/attempts';
import { daysAgoText } from '../lib/relativeDay';
import { firstName, greetingFor } from '../lib/userDisplay';

const panel = "rounded-xl border border-line bg-surface transition-all duration-300 hover:border-primary/30 hover:shadow-glow motion-safe:animate-rise";
const after = (ms: number) => ({ animationDelay: `${ms}ms` });

const stepStyles = [
  { Icon: Code, tone: 'border-primary/40 bg-primary/10 text-primary' },
  { Icon: GitBranch, tone: 'border-danger/40 bg-danger/10 text-danger' },
  { Icon: Target, tone: 'border-violet/40 bg-violet/10 text-violet' },
];

const readinessTone: Record<string, string> = {
  'Early data': 'border-warning/60 bg-warning/10 text-warning',
  Improving: 'border-success/50 bg-success/10 text-success',
  Slipping: 'border-danger/50 bg-danger/10 text-danger',
  Steady: 'border-line-strong bg-surface-raised text-ink-secondary',
};

interface Loaded {
  data: Dashboard | null;
  failed: boolean;
}

function DashboardContent() {
  const { user } = useAuth();
  const name = user ? firstName(user) : null;
  const greeting = greetingFor(new Date().getHours());
  const [loaded, setLoaded] = useState<Loaded>({ data: null, failed: false });

  useEffect(() => {
    let live = true;
    fetchDashboard()
      .then((data) => live && setLoaded({ data, failed: false }))
      .catch(() => live && setLoaded({ data: null, failed: true }));
    return () => {
      live = false;
    };
  }, []);

  const data = loaded.data;
  const last = data?.lastSessionAt ? daysAgoText(data.lastSessionAt) : null;

  const heading = (
    <h1 className="text-4xl font-medium tracking-heading sm:text-5xl">
      {greeting}
      {name && (
        <>
          , <span className="text-primary">{name}</span>
        </>
      )}
    </h1>
  );

  if (loaded.failed) {
    return (
      <div>
        {heading}
        <p role="alert" className="mt-8 rounded-xl border border-line bg-surface p-6 text-ink-secondary">
          We couldn&rsquo;t load your dashboard. Refresh to try again.
        </p>
      </div>
    );
  }

  if (!data) {
    return (
      <div>
        {heading}
        <div role="status" aria-label="Loading your dashboard" className="mt-8 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {[0, 1, 2, 3].map((i) => (
            <div key={i} className="h-36 rounded-xl border border-line bg-surface motion-safe:animate-pulse" />
          ))}
        </div>
      </div>
    );
  }

  if (data.sessionsCompleted === 0) {
    return (
      <div>
        {heading}
        <p className="mt-3 text-ink-secondary">Your progress will show up here after your first session.</p>
        <div className="mt-10 rounded-xl border border-line bg-surface px-6 py-14 text-center">
          <span className="mx-auto grid size-14 place-items-center rounded-lg bg-primary/10 text-primary">
            <BarChart3 className="size-6" aria-hidden />
          </span>
          <p className="mt-5 text-xl font-medium">Not enough data yet</p>
          <p className="mt-2 text-ink-secondary">Finish your first interview to see progress here.</p>
          <Link to="/practice" className={`${primaryLink} mt-6`}>
            Start your first interview
            <ArrowRight className={arrowSlide} aria-hidden />
          </Link>
        </div>
      </div>
    );
  }

  const { readiness } = data;
  const retried = data.retriedQuestions;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-5">
        <div>
          {heading}
          {last && <p className="mt-3 text-ink-secondary">Your last session ended {last}.</p>}
        </div>
        <Link to="/practice" className={primaryLink}>
          Start interview
          <ArrowRight className={arrowSlide} aria-hidden />
        </Link>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard
          Icon={Clock} delay={0}
          label="Sessions completed"
          value={data.sessionsCompleted}
          note={`${data.sessionsThisWeek} this week`}
          tone="text-primary"
        />
        <StatCard
          Icon={BarChart3} delay={90}
          label="Average score"
          value={data.averageScore === null ? '—' : data.averageScore.toFixed(1)}
          note={data.averageNote ?? ''}
          tone="text-violet"
        />
        <StatCard
          Icon={RefreshCw} delay={180}
          label="Retry improvement"
          value={data.retryImprovement === null ? '—' : formatDelta(data.retryImprovement)}
          note={
            retried > 0
              ? `Average change over ${retried} retried ${retried === 1 ? 'question' : 'questions'}`
              : 'Retry a question to see your gain here.'
          }
          tone="text-success"
        />
        <StatCard
          Icon={Flag} delay={270}
          label="Claims defended"
          value={data.claimsTested > 0 ? `${data.claimsDefended} / ${data.claimsTested}` : '—'}
          note={
            data.claimsTested > 0
              ? `${Math.round((100 * data.claimsDefended) / data.claimsTested)}% supported`
              : 'No claims tested yet'
          }
          tone="text-danger"
        />
      </div>

      <div className="grid gap-5 lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
        <section aria-labelledby="trend-heading" style={after(350)} className={`${panel} p-6`}>
          <div className="flex items-center justify-between gap-3">
            <h2 id="trend-heading" className="text-lg font-medium">
              Score trend
            </h2>
            <span className="flex items-center gap-2 text-xs text-ink-secondary">
              <span className="h-0.5 w-5 rounded bg-primary" aria-hidden />
              Overall
            </span>
          </div>
          <TrendChart points={data.trend} />
        </section>
        <TopicBreakdown title="Topic strength" topics={data.topics} />
      </div>

      <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_minmax(0,2fr)]">
        <section aria-labelledby="ready-heading" style={after(450)} className={`${panel} p-6`}>
          <div className="flex items-center justify-between gap-3">
            <h2 id="ready-heading" className="text-lg font-medium">
              Readiness
            </h2>
            <span
              className={`rounded-full border px-3 py-1 text-xs font-semibold ${readinessTone[readiness.label] ?? readinessTone.Steady}`}
            >
              {readiness.label}
            </span>
          </div>
          <p className="mt-6 text-4xl font-light tracking-heading">{readiness.headline}</p>
          <p className="mt-4 text-sm leading-relaxed text-ink-secondary">{readiness.text}</p>
        </section>

        <section aria-labelledby="steps-heading" style={after(550)} className={`${panel} p-6`}>
          <h2 id="steps-heading" className="text-lg font-medium">
            Recommended next steps
          </h2>
          {data.nextSteps.length === 0 ? (
            <p className="mt-4 text-sm text-ink-secondary">Answer a few more questions to get suggestions.</p>
          ) : (
            <ul className="mt-4 divide-y divide-line">
              {data.nextSteps.map((s, i) => {
                const { Icon, tone } = stepStyles[i % stepStyles.length];
                return (
                  <li key={s.title} className="flex flex-wrap items-center gap-4 py-4 first:pt-0 last:pb-0">
                    <span className={`grid size-10 shrink-0 place-items-center rounded-lg border ${tone}`}>
                      <Icon className="size-5" aria-hidden />
                    </span>
                    <div className="min-w-0 flex-1">
                      <p className="font-medium">{s.title}</p>
                      <p className="mt-1 text-sm text-ink-secondary">{s.text}</p>
                    </div>
                    <PracticeButton round={s.round ?? 'technical'} focus={s.focus ? [s.focus] : undefined}>Practise this</PracticeButton>
                  </li>
                );
              })}
            </ul>
          )}
        </section>
      </div>
    </div>
  );
}

/** One steady wrapper, so the page fades in once and does not replay when its data arrives. */
export default function DashboardPage() {
  return (
    <div className="motion-safe:animate-fade-up">
      <DashboardContent />
    </div>
  );
}

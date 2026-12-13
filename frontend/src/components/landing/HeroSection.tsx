import { ArrowRight, Flag, RefreshCw, Search, ShieldCheck } from 'lucide-react';
import type { CSSProperties, ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { ClaimBadge } from '../ui/ClaimBadge';
import { ScoreMeter } from '../ui/ScoreMeter';
import { SpotlightCard } from '../ui/SpotlightCard';
import { arrowSlide, claimCardTone, primaryLink, secondaryLink } from './landingStyles';
import type { ClaimState } from './landingStyles';

const rise = 'motion-safe:animate-fade-up';
const after = (ms: number): CSSProperties => ({ animationDelay: `${ms}ms` });

const exampleClaims: { text: string; status: ClaimState }[] = [
  { text: 'Used MySQL for orders and inventory', status: 'supported' },
  { text: 'Handled concurrent orders', status: 'vague' },
  { text: 'Built a stateless REST API with JWT', status: 'contradicted' },
  { text: 'Deployed on a free-tier host', status: 'untested' },
];

const facts = [
  { big: '8\u201310', small: 'questions per session' },
  { big: '3', small: 'rubric scores per answer' },
  { big: '2', small: 'follow-ups at most per question' },
  { big: 'Any time', small: 'to delete your data' },
];

export function HeroSection() {
  return (
    <section id="home" className="relative scroll-mt-24 overflow-hidden px-5 pb-24 pt-14 text-center sm:pt-20">
      <Backdrop />
      <div className="relative mx-auto max-w-content">
        <span
          className={`${rise} inline-flex items-center gap-2 rounded-full border border-primary/40 bg-primary/5 px-3.5 py-1.5 text-xs font-medium text-primary`}
        >
          <span className="relative flex size-1.5" aria-hidden>
            <span className="absolute inline-flex size-full rounded-full bg-primary opacity-60 motion-safe:animate-ping" />
            <span className="relative inline-flex size-1.5 rounded-full bg-primary" />
          </span>
          Resume-aware AI interviewer
        </span>

        <h1
          className={`${rise} mt-8 text-5xl font-light leading-[0.95] tracking-display sm:text-7xl lg:text-8xl`}
          style={after(100)}
        >
          defend every line{' '}
          <span className="block bg-gradient-to-r from-ink-secondary/40 via-primary to-violet bg-[length:200%_100%] bg-clip-text text-transparent motion-safe:animate-gradient">
            on your resume
          </span>
        </h1>

        <div className="mx-auto mt-14 grid max-w-6xl items-center gap-6 lg:grid-cols-[1fr_minmax(0,420px)_1fr]">
          <div className="hidden flex-col gap-6 text-left lg:flex">
            <Floaty enterMs={500} floatS={0}>
              <SideCard
                icon={<Flag className="size-4" aria-hidden />}
                tone="bg-danger/15 text-danger"
                title="Claims you couldn&rsquo;t defend"
                subtitle="Top of every report"
              >
                <p className="text-sm leading-relaxed text-ink-secondary">
                  &ldquo;Handled concurrent orders&rdquo; came up vague twice. Here is a clearer way to say it.
                </p>
              </SideCard>
            </Floaty>
            <Floaty enterMs={700} floatS={1.2}>
              <SideCard
                icon={<RefreshCw className="size-4" aria-hidden />}
                tone="bg-violet/15 text-violet"
                title="Retry and improve"
                subtitle="Attempt 1 vs attempt 2"
              >
                <div className="flex items-center gap-2 text-xs font-medium">
                  <span className="rounded-full border border-line-strong px-2.5 py-1 text-ink-secondary">Depth 4</span>
                  <ArrowRight className="size-3.5 text-primary" aria-hidden />
                  <span className="rounded-full border border-success/40 bg-success/10 px-2.5 py-1 text-success">
                    Depth 7 &middot; +3
                  </span>
                </div>
              </SideCard>
            </Floaty>
          </div>

          <div className={`${rise} order-first lg:order-none`} style={after(250)}>
            <ExampleResumeCard />
          </div>

          <div className="hidden flex-col gap-6 text-left lg:flex">
            <Floaty enterMs={600} floatS={0.6}>
              <SpotlightCard className="rounded-lg border border-line bg-surface p-5">
                <h2 className="font-semibold">Answer feedback</h2>
                <div className="mt-4 space-y-4">
                  <ScoreMeter label="Correctness" value={7} />
                  <ScoreMeter label="Depth" value={4} />
                  <ScoreMeter label="Clarity" value={8} />
                </div>
              </SpotlightCard>
            </Floaty>
            <Floaty enterMs={800} floatS={1.8}>
              <SideCard
                icon={<ShieldCheck className="size-4" aria-hidden />}
                tone="bg-success/15 text-success"
                title="You own your data"
                subtitle="Delete your resume or account any time"
              >
                {null}
              </SideCard>
            </Floaty>
          </div>
        </div>
        <p className="mt-6 text-xs text-ink-secondary">Example data, shown for illustration.</p>

        <div className={`${rise} mt-10 flex flex-col items-center justify-center gap-3 sm:flex-row`} style={after(900)}>
          <Link to="/signup" className={primaryLink}>
            Start practising
            <ArrowRight className={arrowSlide} aria-hidden />
          </Link>
          <a href="#how-it-works" className={secondaryLink}>
            See how it works
          </a>
        </div>

        <div
          className={`${rise} mx-auto mt-16 grid max-w-5xl grid-cols-2 gap-y-8 rounded-xl border border-line bg-surface/70 py-8 lg:grid-cols-4`}
          style={after(1050)}
        >
          {facts.map((f) => (
            <div key={f.small} className="group px-4 lg:border-l lg:border-line lg:first:border-l-0">
              <p className="text-4xl font-light tracking-heading transition-colors duration-300 group-hover:text-primary">{f.big}</p>
              <p className="mt-2 text-sm text-ink-secondary">{f.small}</p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}

/** Slides in once, then floats up and down slowly. */
function Floaty({ enterMs, floatS, children }: { enterMs: number; floatS: number; children: ReactNode }) {
  return (
    <div className={rise} style={after(enterMs)}>
      <div className="motion-safe:animate-float" style={{ animationDelay: `${floatS}s` }}>
        {children}
      </div>
    </div>
  );
}

function ExampleResumeCard() {
  return (
    <div className="relative overflow-hidden rounded-xl border border-primary/30 bg-surface p-5 text-left shadow-glow">
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-lg font-semibold tracking-heading">Mahi Tank</p>
          <p className="text-xs text-ink-secondary">B.Tech CSE &middot; Final year</p>
        </div>
        <span className="inline-flex items-center gap-1.5 rounded-sm border border-primary/40 px-3 py-1.5 text-xs font-semibold text-primary">
          <Search className="size-3.5" aria-hidden />
          Scanning
        </span>
      </div>
      <p className="mt-5 border-t border-line pt-4 text-xs text-ink-secondary">Project &middot; Online Shopping</p>
      <ul className="mt-3 space-y-2.5">
        {exampleClaims.map((c, i) => (
          <li
            key={c.text}
            className={`${rise} flex items-center justify-between gap-3 rounded-md border px-3.5 py-3 transition-transform duration-200 hover:translate-x-1 ${claimCardTone[c.status]}`}
            style={after(700 + i * 180)}
          >
            <span className="text-sm">{c.text}</span>
            <ClaimBadge status={c.status} />
          </li>
        ))}
      </ul>
      <p className="mt-4 text-xs text-ink-secondary">Example resume, shown for illustration.</p>
    </div>
  );
}

function SideCard({
  icon,
  tone,
  title,
  subtitle,
  children,
}: {
  icon: ReactNode;
  tone: string;
  title: string;
  subtitle: string;
  children: ReactNode;
}) {
  return (
    <SpotlightCard className="rounded-lg border border-line bg-surface p-5">
      <div className="flex items-center gap-3">
        <span className={`grid size-9 place-items-center rounded-sm ${tone}`}>{icon}</span>
        <div>
          <h2 className="text-sm font-semibold">{title}</h2>
          <p className="text-xs text-ink-secondary">{subtitle}</p>
        </div>
      </div>
      {children && <div className="mt-4">{children}</div>}
    </SpotlightCard>
  );
}

function Backdrop() {
  const fade = 'radial-gradient(ellipse 70% 60% at 50% 30%, #000 20%, transparent 75%)';
  return (
    <div className="pointer-events-none absolute inset-0" aria-hidden>
      <div className="absolute -left-32 -top-24 size-[460px] rounded-full bg-violet/25 blur-3xl motion-safe:animate-drift" />
      <div className="absolute -right-24 top-1/3 size-[420px] rounded-full bg-primary/15 blur-3xl [animation-delay:-9s] motion-safe:animate-drift" />
      <div
        className="absolute inset-0 opacity-[0.06]"
        style={{
          backgroundImage:
            'linear-gradient(rgb(var(--text)) 1px, transparent 1px), linear-gradient(90deg, rgb(var(--text)) 1px, transparent 1px)',
          backgroundSize: '56px 56px',
          maskImage: fade,
          WebkitMaskImage: fade,
        }}
      />
    </div>
  );
}
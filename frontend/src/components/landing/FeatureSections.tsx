import { ArrowRight, Check, Code, Flag, GitBranch, Target, Users } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useInView } from '../../hooks/useInView';
import { ClaimBadge } from '../ui/ClaimBadge';
import { Reveal } from '../ui/Reveal';
import { SpotlightCard } from '../ui/SpotlightCard';
import { arrowSlide, claimCardTone, secondaryLink } from './landingStyles';
import type { ClaimState } from './landingStyles';

export function Statement() {
  return (
    <section className="mx-auto max-w-4xl px-5 py-24 text-center sm:py-32">
      <Reveal>
        <p className="text-3xl font-medium leading-tight tracking-heading sm:text-5xl">
          Interviewers read your resume line by line.
        </p>
      </Reveal>
      <Reveal delay={250}>
        <p className="mt-3 text-3xl font-medium leading-tight tracking-heading text-ink-secondary/40 sm:text-5xl">
          Practise with someone who does the same, and find the{' '}
          <span className="text-primary">weak lines</span> before they do.
        </p>
      </Reveal>
    </section>
  );
}

const steps = [
  { title: 'Upload your resume', text: 'PDF only. Check what we read and fix anything that looks off.' },
  { title: 'We list your claims', text: 'Skills, projects and achievements that an interviewer could test.' },
  { title: 'Answer questions', text: 'One at a time. Weak spots get up to two follow-ups.' },
  { title: 'Retry and compare', text: 'Try the same question again and see exactly what improved.' },
  { title: 'Read your report', text: 'Claims you couldn\u2019t defend come first, with better ways to say them.' },
];

export function HowItWorks() {
  const { ref, inView } = useInView<HTMLDivElement>();
  return (
    <section id="how-it-works" className="mx-auto max-w-content scroll-mt-24 px-5 py-16">
      <Reveal>
        <h2 className="max-w-md text-4xl font-medium tracking-heading sm:text-5xl">From upload to a plan, in one sitting</h2>
      </Reveal>
      <div ref={ref} className="relative mt-12">
        <span
          aria-hidden
          className={`absolute left-[22px] top-[22px] hidden h-px origin-left bg-gradient-to-r from-primary via-violet to-transparent transition-transform duration-[1400ms] ease-out lg:right-[16%] lg:block ${
            inView ? 'scale-x-100' : 'motion-safe:scale-x-0'
          }`}
        />
        <ol className="grid gap-8 sm:grid-cols-2 lg:grid-cols-5">
          {steps.map((s, i) => (
            <li key={s.title}>
              <Reveal delay={i * 120} className="group">
                <span className="relative z-10 grid size-11 place-items-center rounded-full border border-primary/50 bg-bg font-semibold text-primary transition-all duration-300 group-hover:scale-110 group-hover:bg-primary group-hover:text-primary-on group-hover:shadow-glow">
                  {i + 1}
                </span>
                <h3 className="mt-4 font-semibold">{s.title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-ink-secondary">{s.text}</p>
              </Reveal>
            </li>
          ))}
        </ol>
      </div>
    </section>
  );
}

const claimPoints = [
  'Evidence excerpt for every status',
  'A suggested better explanation',
  'Targeted follow-ups on weak claims',
];

export function ClaimsShowcase() {
  return (
    <section className="mx-auto grid max-w-content items-center gap-12 px-5 py-20 lg:grid-cols-2">
      <Reveal>
        <span className="inline-flex items-center gap-2 rounded-sm border border-danger/40 bg-danger/5 px-3 py-1.5 text-xs font-semibold text-danger">
          <Flag className="size-3.5" aria-hidden />
          The one thing generic tools skip
        </span>
        <h2 className="mt-6 text-4xl font-medium tracking-heading sm:text-5xl">Find the claims you can&rsquo;t defend</h2>
        <p className="mt-5 max-w-md text-lg leading-relaxed text-ink-secondary">
          Every project line becomes a claim. As you answer, each one is marked supported, vague or inconsistent, with the
          exact words that decided it.
        </p>
        <ul className="mt-6 space-y-3">
          {claimPoints.map((p) => (
            <li key={p} className="flex items-center gap-3 text-ink-secondary">
              <Check className="size-4 text-success" aria-hidden />
              {p}
            </li>
          ))}
        </ul>
      </Reveal>

      <Reveal delay={150}>
        <div className="rounded-xl border border-danger/30 bg-surface p-6">
          <div className="flex items-center justify-between gap-3">
            <h3 className="text-lg font-medium">Claims you couldn&rsquo;t defend</h3>
            <span className="text-sm text-ink-secondary">Example &middot; 2 of 5</span>
          </div>
          <Reveal delay={350}>
            <ExampleClaim
              status="contradicted"
              title="Built a stateless REST API with JWT"
              quote={'\u201CI kept the user id in a server session\u2026\u201D'}
              better="Say where the token is verified and what it carries."
            />
          </Reveal>
          <Reveal delay={550}>
            <ExampleClaim
              status="vague"
              title="Handled concurrent orders"
              quote={'\u201CWe used a transaction, I think.\u201D'}
              better="Name the isolation level and the failure case."
            />
          </Reveal>
        </div>
      </Reveal>
    </section>
  );
}

function ExampleClaim({ status, title, quote, better }: { status: ClaimState; title: string; quote: string; better: string }) {
  return (
    <SpotlightCard className={`mt-4 rounded-lg border p-5 ${claimCardTone[status]}`}>
      <div className="flex items-start justify-between gap-3">
        <h4 className="font-semibold">{title}</h4>
        <ClaimBadge status={status} />
      </div>
      <p className="mt-4 rounded-md bg-surface-sunken px-4 py-3 font-mono text-sm text-ink-secondary">{quote}</p>
      <p className="mt-4 text-sm">
        <span className="font-semibold text-primary">Better: </span>
        <span className="text-ink-secondary">{better}</span>
      </p>
    </SpotlightCard>
  );
}

const rounds: { title: string; text: string; Icon: LucideIcon; tone: string }[] = [
  { title: 'HR', text: 'Introductions and behavioural questions, shaped by your role.', Icon: Users, tone: 'bg-violet/15 text-violet' },
  { title: 'Technical', text: 'OS, DBMS and OOP tied to the skills you listed.', Icon: Code, tone: 'bg-primary/15 text-primary' },
  { title: 'Project deep-dive', text: 'Design, trade-offs and failure cases for each project.', Icon: GitBranch, tone: 'bg-danger/15 text-danger' },
  { title: 'DSA discussion', text: 'Explain approach, complexity and edge cases out loud.', Icon: Target, tone: 'bg-success/15 text-success' },
];

export function Rounds() {
  return (
    <section id="rounds" className="mx-auto max-w-content scroll-mt-24 px-5 py-20">
      <Reveal className="flex flex-wrap items-end justify-between gap-6">
        <h2 className="max-w-lg text-4xl font-medium tracking-heading sm:text-5xl">Four rounds, each built from your resume</h2>
        <Link to="/signup" className={secondaryLink}>
          Start practising
          <ArrowRight className={arrowSlide} aria-hidden />
        </Link>
      </Reveal>
      <div className="mt-10 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {rounds.map(({ title, text, Icon, tone }, i) => (
          <Reveal key={title} delay={i * 120} className="h-full">
            <SpotlightCard className="flex h-full min-h-[220px] flex-col justify-between rounded-xl border border-line bg-surface p-6 hover:border-primary/40">
              <span
                className={`grid size-11 place-items-center rounded-md transition-transform duration-300 group-hover:-rotate-6 group-hover:scale-110 ${tone}`}
              >
                <Icon className="size-5" aria-hidden />
              </span>
              <div>
                <h3 className="mt-10 text-xl font-medium tracking-heading">{title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-ink-secondary">{text}</p>
              </div>
            </SpotlightCard>
          </Reveal>
        ))}
      </div>
    </section>
  );
}

function MiniBar({ label, value, active, show }: { label: string; value: number; active: boolean; show: boolean }) {
  return (
    <div className="mt-4">
      <div className="flex items-center justify-between text-sm">
        <span className="text-ink-secondary">{label}</span>
        <span className="font-mono">{value}/10</span>
      </div>
      <div className="mt-2 h-1.5 rounded-full bg-line" aria-hidden>
        <div
          className={`h-full rounded-full transition-all duration-1000 ease-out ${active ? 'bg-primary' : 'bg-ink-muted'}`}
          style={{ width: show ? `${value * 10}%` : '0%' }}
        />
      </div>
    </div>
  );
}

export function ScoresShowcase() {
  const { ref, inView } = useInView<HTMLDivElement>();
  return (
    <section className="mx-auto grid max-w-content items-center gap-12 px-5 py-20 lg:grid-cols-2">
      <div ref={ref}>
        <SpotlightCard className="rounded-xl border border-primary/30 bg-surface p-6">
          <div className="flex items-center justify-between gap-3">
            <h3 className="text-lg font-medium">Attempt 1 vs attempt 2</h3>
            <span
              className={`rounded-full border border-success/40 bg-success/10 px-3 py-1 text-xs font-semibold text-success transition-all delay-700 duration-500 ${
                inView ? '' : 'motion-safe:scale-75 motion-safe:opacity-0'
              }`}
            >
              +3 depth
            </span>
          </div>
          <div className="mt-5 grid gap-4 sm:grid-cols-2">
            <div className="rounded-lg border border-line bg-surface-raised p-4">
              <p className="text-xs text-ink-secondary">Attempt 1</p>
              <MiniBar label="Depth" value={4} active={false} show={inView} />
              <MiniBar label="Clarity" value={6} active={false} show={inView} />
            </div>
            <div className="rounded-lg border border-primary/40 bg-primary/5 p-4">
              <p className="text-xs text-primary">Attempt 2</p>
              <MiniBar label="Depth" value={7} active show={inView} />
              <MiniBar label="Clarity" value={8} active show={inView} />
            </div>
          </div>
          <p className="mt-4 text-xs text-ink-secondary">Example scores. Feedback is generated by AI and may be imperfect.</p>
        </SpotlightCard>
      </div>

      <Reveal delay={150}>
        <h2 className="text-4xl font-medium tracking-heading sm:text-5xl">Scores that say what to fix</h2>
        <p className="mt-5 max-w-md text-lg leading-relaxed text-ink-secondary">
          Every answer gets three scores, a plain-language reason, what went well and what to improve. Too little data? We
          say so instead of guessing.
        </p>
      </Reveal>
    </section>
  );
}
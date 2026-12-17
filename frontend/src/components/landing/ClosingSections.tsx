import { ArrowRight, Check, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Reveal } from '../ui/Reveal';
import { SpotlightCard } from '../ui/SpotlightCard';
import { arrowSlide, primaryLink, secondaryLink } from './landingStyles';

const privacyPoints = [
  'We store your resume, answers and scores so you can track progress.',
  'An external AI provider reads your resume and answer text to score it.',
  'We never sell your data.',
  'You can delete your resume, sessions or account any time in Settings.',
];

export function PrivacySection() {
  return (
    <section id="privacy" className="mx-auto max-w-content scroll-mt-24 px-5 py-16">
      <Reveal>
        <div className="rounded-xl border border-line bg-surface p-8 sm:p-10">
          <span className="grid size-12 place-items-center rounded-lg bg-success/15 text-success">
            <ShieldCheck className="size-6" aria-hidden />
          </span>
          <h2 className="mt-5 text-3xl font-medium tracking-heading sm:text-4xl">Your data stays yours</h2>
          <ul className="mt-6 grid gap-4 sm:grid-cols-2">
            {privacyPoints.map((p, i) => (
              <li key={p}>
                <Reveal delay={150 + i * 120} className="h-full">
                  <SpotlightCard className="flex h-full items-start gap-3 rounded-lg border border-line bg-surface-raised p-4 text-ink-secondary">
                    <Check className="mt-0.5 size-4 shrink-0 text-success" aria-hidden />
                    {p}
                  </SpotlightCard>
                </Reveal>
              </li>
            ))}
          </ul>
        </div>
      </Reveal>
    </section>
  );
}

export function FinalCta() {
  return (
    <section className="mx-auto max-w-content px-5 py-16">
      <Reveal>
        <div className="relative overflow-hidden rounded-xl border border-line bg-surface px-6 py-20 text-center">
          <div className="pointer-events-none absolute inset-0" aria-hidden>
            <div className="absolute -left-20 -top-20 size-[360px] rounded-full bg-violet/25 blur-3xl motion-safe:animate-drift" />
            <div className="absolute -bottom-24 -right-16 size-[360px] rounded-full bg-primary/20 blur-3xl [animation-delay:-8s] motion-safe:animate-drift" />
          </div>
          <h2 className="relative mx-auto max-w-3xl text-4xl font-light leading-tight tracking-display sm:text-6xl">
            Walk into your interview knowing your resume
          </h2>
          <div className="relative mt-10 flex flex-col items-center justify-center gap-3 sm:flex-row">
            <Link to="/signup" className={primaryLink}>
              Start practising
              <ArrowRight className={arrowSlide} aria-hidden />
            </Link>
            <a href="/privacy" className={secondaryLink}>
              Read the privacy notice
            </a>
          </div>
        </div>
      </Reveal>
    </section>
  );
}
import { BarChart3, FileText, RefreshCw, Sparkles, Target } from 'lucide-react';
import type { ReactNode } from 'react';

const features = [
  { text: 'Questions built from your own resume', Icon: FileText, tone: 'text-primary border-primary/40', indent: 'ml-0' },
  { text: 'Follow-ups when an answer is weak', Icon: RefreshCw, tone: 'text-warning border-warning/40', indent: 'ml-[38%]' },
  { text: 'Scores with a clear reason', Icon: BarChart3, tone: 'text-danger border-danger/40', indent: 'ml-[4%]' },
  { text: 'Retry and see exactly what improved', Icon: Target, tone: 'text-success border-success/40', indent: 'ml-[42%]' },
];

/** Shared by sign-up and log-in: story on the left (desktop only), form card on the right. */
export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="relative min-h-screen overflow-hidden">
      <Backdrop />

      <div className="relative grid min-h-screen lg:grid-cols-[57%_43%]">
        <aside className="hidden flex-col px-16 py-14 lg:flex">
          <Logo />
          <ul className="mt-12 flex max-w-2xl flex-col gap-8">
            {features.map(({ text, Icon, tone, indent }) => (
              <li
                key={text}
                className={`${indent} flex w-fit items-center gap-3 rounded-full border bg-bg/80 px-6 py-3.5 font-semibold ${tone}`}
              >
                <Icon className="size-4" aria-hidden />
                {text}
              </li>
            ))}
          </ul>
          <div className="mt-auto pt-20">
            <h1 className="text-6xl font-light leading-[0.95] tracking-display">
              Your resume,
              <br />
              <span className="text-primary">tested.</span>
            </h1>
            <p className="mt-6 max-w-md text-lg leading-relaxed text-ink-secondary">
              Practise on the projects you actually listed, then fix the lines you couldn’t defend.
            </p>
          </div>
        </aside>

        <main className="flex flex-col items-center justify-center px-5 py-10">
          <div className="mb-8 lg:hidden">
            <Logo />
          </div>
          {children}
        </main>
      </div>
    </div>
  );
}

/** One full-screen background behind both halves, so there is no hard edge in the middle. */
function Backdrop() {
  const fade = 'radial-gradient(ellipse 85% 75% at 40% 45%, #000 20%, transparent 80%)';
  return (
    <div className="pointer-events-none absolute inset-0" aria-hidden>
      <div
        className="absolute inset-0"
        style={{
          background:
            'radial-gradient(ellipse at 18% 12%, rgb(var(--violet) / 0.28), transparent 50%), radial-gradient(ellipse at 88% 92%, rgb(var(--primary) / 0.10), transparent 45%)',
        }}
      />
      <div
        className="absolute inset-0 opacity-[0.07]"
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

function Logo() {
  return (
    <div className="flex items-center gap-2.5">
      <span className="grid size-8 place-items-center rounded-sm bg-primary text-primary-on">
        <Sparkles className="size-4" aria-hidden />
      </span>
      <span className="text-xl font-semibold tracking-heading">MockMate</span>
    </div>
  );
}
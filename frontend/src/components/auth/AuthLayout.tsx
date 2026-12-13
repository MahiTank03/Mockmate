import { BarChart3, FileText, RefreshCw, Sparkles, Target } from 'lucide-react';
import type { ReactNode } from 'react';

const features = [
  { text: 'Questions built from your own resume', Icon: FileText, tone: 'text-primary border-primary/40 hover:shadow-glow', indent: 'ml-0' },
  { text: 'Follow-ups when an answer is weak', Icon: RefreshCw, tone: 'text-warning border-warning/40 hover:border-warning/80', indent: 'ml-[38%]' },
  { text: 'Scores with a clear reason', Icon: BarChart3, tone: 'text-danger border-danger/40 hover:border-danger/80', indent: 'ml-[4%]' },
  { text: 'Retry and see exactly what improved', Icon: Target, tone: 'text-success border-success/40 hover:border-success/80', indent: 'ml-[42%]' },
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
            {features.map(({ text, Icon, tone, indent }, i) => (
              <li
                key={text}
                className={`${indent} w-fit motion-safe:animate-fade-up`}
                style={{ animationDelay: `${200 + i * 150}ms` }}
              >
                <div className="motion-safe:animate-float" style={{ animationDelay: `${i * 0.7}s` }}>
                  <div
                    className={`flex w-fit items-center gap-3 rounded-full border bg-bg/80 px-6 py-3.5 font-semibold backdrop-blur transition-all duration-300 hover:-translate-y-0.5 hover:scale-[1.03] ${tone}`}
                  >
                    <Icon className="size-4" aria-hidden />
                    {text}
                  </div>
                </div>
              </li>
            ))}
          </ul>
          <div className="mt-auto pt-20 motion-safe:animate-fade-up" style={{ animationDelay: '900ms' }}>
            <h1 className="text-6xl font-light leading-[0.95] tracking-display">
              Your resume,
              <br />
              <span className="bg-gradient-to-r from-primary via-violet to-primary bg-[length:200%_100%] bg-clip-text text-transparent motion-safe:animate-gradient">
                tested.
              </span>
            </h1>
            <p className="mt-6 max-w-md text-lg leading-relaxed text-ink-secondary">
              Practise on the projects you actually listed, then fix the lines you couldn&rsquo;t defend.
            </p>
          </div>
        </aside>

        <main className="flex flex-col items-center justify-center px-5 py-10">
          <div className="mb-8 lg:hidden">
            <Logo />
          </div>
          <div className="flex w-full justify-center motion-safe:animate-fade-up" style={{ animationDelay: '150ms' }}>
            {children}
          </div>
        </main>
      </div>
    </div>
  );
}

/** One full-screen background behind both halves: soft colour glows that drift slowly, plus a faint grid. */
function Backdrop() {
  const fade = 'radial-gradient(ellipse 85% 75% at 40% 45%, #000 20%, transparent 80%)';
  return (
    <div className="pointer-events-none absolute inset-0" aria-hidden>
      <div className="absolute -left-24 top-10 size-[420px] rounded-full bg-violet/25 blur-3xl motion-safe:animate-drift" />
      <div className="absolute bottom-0 left-[30%] size-[360px] rounded-full bg-primary/15 blur-3xl [animation-delay:-6s] motion-safe:animate-drift" />
      <div className="absolute right-[6%] top-[22%] size-[380px] rounded-full bg-violet/20 blur-3xl [animation-delay:-11s] motion-safe:animate-drift" />
      <div className="absolute -bottom-20 right-0 size-[320px] rounded-full bg-danger/10 blur-3xl [animation-delay:-3s] motion-safe:animate-drift" />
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
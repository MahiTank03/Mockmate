import { Check } from 'lucide-react';

interface Props {
  steps: string[];
  current: number; // 1-based
}

/** Numbered steps. Finished steps show a tick, the current step is outlined. */
export function Stepper({ steps, current }: Props) {
  return (
    <ol className="flex items-center justify-center" aria-label="Onboarding progress">
      {steps.map((label, i) => {
        const n = i + 1;
        const done = n < current;
        const active = n === current;
        const circle = done
          ? 'border-primary bg-primary text-primary-on'
          : active
            ? 'border-primary text-primary'
            : 'border-line-strong text-ink-muted';
        return (
          <li key={label} className="flex items-center" aria-current={active ? 'step' : undefined}>
            {i > 0 && (
              <span
                className={`mx-3 h-px w-8 sm:w-20 ${n <= current ? 'bg-primary' : 'bg-line-strong'}`}
                aria-hidden
              />
            )}
            <span className={`grid size-9 place-items-center rounded-full border text-sm font-semibold ${circle}`}>
              {done ? <Check className="size-4" aria-hidden /> : n}
            </span>
            <span className={`ml-2 hidden text-sm font-medium sm:inline ${done || active ? 'text-ink' : 'text-ink-muted'}`}>
              {label}
            </span>
          </li>
        );
      })}
    </ol>
  );
}
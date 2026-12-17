import type { Feedback } from '../../lib/api/sessions';
import type { RetryAttempt } from '../../lib/api/retries';
import { average, compareAttempts, formatDelta } from '../../lib/attempts';
import { FeedbackCard } from './FeedbackCard';
import { ChevronDown } from 'lucide-react';

interface Props {
  firstAnswer: string | null;
  first: Feedback;
  attempt: RetryAttempt;
}

export function RetryComparison({ firstAnswer, first, attempt }: Props) {
  const second = attempt.feedback;
  const change = compareAttempts(first, second);
  const tone =
    change.overall > 0
      ? 'border-success/50 bg-success/10 text-success'
      : change.overall < 0
        ? 'border-warning/50 bg-warning/10 text-warning'
        : 'border-line-strong bg-surface-raised text-ink-secondary';

  return (
    <section
      id="retry-compare"
      aria-labelledby="retry-compare-heading"
      className="scroll-mt-28 rounded-2xl border border-line bg-surface p-6 motion-safe:animate-fade-up sm:p-8"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 id="retry-compare-heading" className="text-xl font-medium">
          Attempt 1 vs attempt 2
        </h2>
        <span className={`rounded-full border px-3 py-1 text-xs font-semibold ${tone}`}>
          {change.parts.length > 0 ? change.parts.join(' · ') : 'No change'}
          {change.overall !== 0 && ` · ${formatDelta(change.overall)} overall`}
        </span>
      </div>

      <div className="mt-5 grid gap-4 md:grid-cols-2">
        <article className="rounded-xl border border-line bg-surface-raised p-5">
          <p className="text-sm text-ink-secondary">
            Attempt 1 · Overall <span className="font-mono">{average(first).toFixed(1)}</span>
          </p>
          <p className="mt-3 whitespace-pre-wrap break-words font-mono text-[13px] leading-relaxed text-ink-secondary">
            {firstAnswer ?? '—'}
          </p>
        </article>
        <article className="rounded-xl border border-primary/40 bg-primary/5 p-5">
          <p className="text-sm text-primary">
            Attempt 2 · Overall <span className="font-mono">{average(second).toFixed(1)}</span>
          </p>
          <p className="mt-3 whitespace-pre-wrap break-words font-mono text-[13px] leading-relaxed">{attempt.answer}</p>
        </article>
      </div>

      <details className="group mt-4 rounded-xl border border-line p-5">
        <summary className="flex cursor-pointer list-none items-center justify-between gap-3 font-semibold [&::-webkit-details-marker]:hidden">
          Feedback on attempt 2
          <ChevronDown className="size-4 transition-transform group-open:rotate-180" aria-hidden />
        </summary>
        <div className="mt-4">
          <FeedbackCard feedback={second} />
        </div>
      </details>
    </section>
  );
}
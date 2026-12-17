import { ChevronDown } from 'lucide-react';
import { useState } from 'react';
import type { ReactNode } from 'react';
import type { RetryAttempt } from '../../lib/api/retries';
import type { Turn } from '../../lib/api/sessions';
import { FeedbackCard } from './FeedbackCard';
import { RetryComparison } from './RetryComparison';

interface Props {
  turn: Turn;
  /** The question being answered or reviewed now. Older ones are folded away. */
  focused: boolean;
  /** The answer being reviewed right now, before the server sends it back. */
  pendingAnswer?: string;
  onContinue?: () => void;
  /** The robot and its controls, shown beside the question. */
  lead?: ReactNode;
  /** The second attempt, if the student retried this question. */
  attempt?: RetryAttempt;
  /** Set only while this question can still be retried. */
  onRetry?: () => void;
  /** The answer box for a retry that is being written. */
  retryBox?: ReactNode;
}

const followUpTag = (
  <span className="rounded-md border border-primary/40 bg-primary/10 px-2.5 py-1 text-xs font-semibold text-primary">
    Follow-up
  </span>
);

function Answer({ text }: { text: string }) {
  return (
    <section className="rounded-2xl border border-line bg-surface/60 p-6 sm:p-8">
      <h3 className="text-xs font-semibold uppercase tracking-widest text-ink-muted">Your answer</h3>
      <p className="mt-3 whitespace-pre-wrap break-words text-base leading-relaxed">{text}</p>
    </section>
  );
}

export function ChatTurn({ turn, focused, pendingAnswer, onContinue, lead, attempt, onRetry, retryBox }: Props) {
  const [open, setOpen] = useState(false);
  const answer = turn.answer ?? pendingAnswer;
  const skipped = turn.evalStatus === 'skipped';
  const f = turn.feedback;

  if (!focused) {
    const average = f ? ((f.correctness + f.depth + f.clarity) / 3).toFixed(1) : null;
    return (
      <div className="flex flex-col gap-4">
        <button
          type="button"
          aria-expanded={open}
          onClick={() => setOpen((o) => !o)}
          className="flex w-full items-center gap-4 rounded-xl border border-line bg-surface/60 px-5 py-4 text-left text-sm transition-colors hover:border-primary/40"
        >
          {turn.followUp && followUpTag}
          <span className="min-w-0 flex-1 truncate text-ink-secondary">{turn.question}</span>
          <span className="font-mono text-primary">{average ? `${average}/10` : skipped ? 'Skipped' : ''}</span>
          <ChevronDown className={`size-4 shrink-0 transition-transform ${open ? 'rotate-180' : ''}`} aria-hidden />
        </button>
        {open && (
          <>
            <p className="px-1 text-base leading-relaxed">{turn.question}</p>
            {answer && <Answer text={answer} />}
            {f && <FeedbackCard feedback={f} />}
            {attempt && f && <RetryComparison firstAnswer={answer ?? null} first={f} attempt={attempt} />}
          </>
        )}
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-5">
      <section className="rounded-2xl border border-line bg-surface p-6 motion-safe:animate-fade-up sm:p-8">
        <div className="flex flex-col items-center gap-6 sm:flex-row sm:items-start">
          {lead && <div className="w-44 shrink-0">{lead}</div>}
          <div className="w-full min-w-0 flex-1">
            <div className="flex items-center gap-3">
              <span className="size-2 rounded-full bg-violet" aria-hidden />
              <h2 className="text-xs font-semibold uppercase tracking-widest text-ink-muted">Interviewer</h2>
              {turn.followUp && followUpTag}
            </div>
            <p className="mt-4 text-xl font-medium leading-relaxed sm:text-2xl">{turn.question}</p>
          </div>
        </div>
      </section>

      {answer && <Answer text={answer} />}
      {skipped && <p className="text-center text-sm text-ink-muted">Question skipped</p>}
      {f && <FeedbackCard feedback={f} onContinue={onContinue} onRetry={onRetry} />}
      {retryBox}
      {attempt && f && <RetryComparison firstAnswer={answer ?? null} first={f} attempt={attempt} />}
    </div>
  );
}
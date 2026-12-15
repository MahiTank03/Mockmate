import { useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { AnswerComposer } from '../components/interview/AnswerComposer';
import { ClaimsSidebar } from '../components/interview/ClaimsSidebar';
import { FeedbackCard } from '../components/interview/FeedbackCard';
import { Button } from '../components/ui/Button';
import { Logo } from '../components/ui/Logo';
import { beginInterview, fetchInterview, finishInterview, skipQuestion, submitAnswer } from '../lib/api/sessions';
import type { Interview, Turn } from '../lib/api/sessions';
import { clearDraft } from '../lib/draft';

const roundNames: Record<string, string> = {
  hr: 'HR',
  technical: 'Technical',
  project: 'Project deep-dive',
  dsa: 'DSA discussion',
};

/** A new session has no question yet, so ask the server to make one. */
async function load(id: string) {
  const view = await fetchInterview(id);
  return view.status === 'active' && view.state === 'CREATED' ? beginInterview(id) : view;
}

const messageOf = (e: unknown) => (e instanceof Error ? e.message : 'Something went wrong. Try again.');

function useOnline() {
  const [online, setOnline] = useState(navigator.onLine);
  useEffect(() => {
    const update = () => setOnline(navigator.onLine);
    window.addEventListener('online', update);
    window.addEventListener('offline', update);
    return () => {
      window.removeEventListener('online', update);
      window.removeEventListener('offline', update);
    };
  }, []);
  return online;
}

export default function InterviewPage() {
  const { id = '' } = useParams();
  const [view, setView] = useState<Interview | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState<{ label: string; answer?: string } | null>(null);
  const [holdId, setHoldId] = useState<string | null>(null);
  const [openIds, setOpenIds] = useState<string[]>([]);
  const sendIds = useRef<Record<string, string>>({});
  const end = useRef<HTMLDivElement>(null);
  const online = useOnline();

  useEffect(() => {
    let live = true;
    load(id)
      .then((v) => live && setView(v))
      .catch((e) => live && setLoadError(messageOf(e)));
    return () => {
      live = false;
    };
  }, [id]);

  // The server is still working (for example after a page reload), so check again soon.
  const waiting = view?.status === 'active' && view.state !== 'AWAITING_ANSWER';
  useEffect(() => {
    if (!waiting || busy || loadError) return;
    let live = true;
    const timer = window.setTimeout(() => {
      load(id)
        .then((v) => live && setView(v))
        .catch((e) => live && setLoadError(messageOf(e)));
    }, 3000);
    return () => {
      live = false;
      window.clearTimeout(timer);
    };
  }, [id, view, waiting, busy, loadError]);

  useEffect(() => {
    end.current?.scrollIntoView?.({ block: 'end' });
  }, [view?.turns.length, busy, holdId]);

  async function run(label: string, action: () => Promise<Interview>, answer?: string) {
    setBusy({ label, answer });
    setNotice(null);
    try {
      const next = await action();
      setView(next);
      return next;
    } catch (e) {
      setNotice(messageOf(e));
      try {
        setView(await fetchInterview(id));
      } catch {
        // The message above is enough.
      }
      return null;
    } finally {
      setBusy(null);
    }
  }

  async function send(turn: Turn, text: string) {
    // The same id is reused on a retry, so one answer is never counted twice.
    const sendId = (sendIds.current[turn.id] ??= crypto.randomUUID());
    const next = await run('Reviewing your answer', () => submitAnswer(id, text, sendId), text);
    const saved = next?.turns.find((t) => t.id === turn.id);
    if (saved?.answer) clearDraft(turn.id);
    if (saved?.evalStatus === 'scored') setHoldId(turn.id);
  }

  function skip() {
    void run('Writing the next question', () => skipQuestion(id));
  }

  function endSession() {
    if (!window.confirm('End this session now?')) return;
    setHoldId(null);
    void run('Ending the session', () => finishInterview(id));
  }

  if (!view) {
    return (
      <div className="grid min-h-screen place-items-center px-5 text-center">
        {loadError ? (
          <div>
            <p role="alert">{loadError}</p>
            <Link to="/practice" className="mt-4 inline-block text-primary underline">
              Back to Practice
            </Link>
          </div>
        ) : (
          <p className="text-ink-secondary">Preparing your first question. This can take a minute...</p>
        )}
      </div>
    );
  }

  const active = view.status === 'active';
  const current = view.turns[view.turns.length - 1];
  const held = view.turns.findIndex((t) => t.id === holdId);
  const shown = held >= 0 ? view.turns.slice(0, held + 1) : view.turns;
  const free = active && !busy && held < 0 && view.state === 'AWAITING_ANSWER';

  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-20 flex flex-wrap items-center justify-between gap-4 border-b border-line bg-bg/90 px-5 py-4 backdrop-blur sm:px-10">
        <div className="flex items-center gap-5">
          <Logo />
          <div className="border-l border-line pl-5">
            <p className="text-sm font-semibold">{roundNames[view.round] ?? view.round}</p>
            <p className="text-xs capitalize text-ink-secondary">{view.difficulty}</p>
          </div>
        </div>
        {view.questionNumber > 0 && (
          <div className="flex items-center gap-4">
            <p className="text-sm text-ink-secondary">
              Question {view.questionNumber} of {view.questionCount}
            </p>
            <div className="h-1.5 w-40 overflow-hidden rounded-full bg-line" aria-hidden>
              <div
                className="h-full rounded-full bg-primary"
                style={{ width: `${(view.questionNumber / view.questionCount) * 100}%` }}
              />
            </div>
          </div>
        )}
        {active ? (
          <Button variant="secondary" size="sm" disabled={!!busy} onClick={endSession}>
            End session
          </Button>
        ) : (
          <Link to="/practice" className="text-sm text-primary underline">
            Back to Practice
          </Link>
        )}
      </header>

      <main className="mx-auto grid max-w-content items-start gap-8 px-5 py-8 lg:grid-cols-[minmax(0,1fr)_330px]">
        <div className="flex flex-col gap-5">
          {shown.map((turn) => {
            const answer = turn.answer ?? (turn.id === current?.id ? busy?.answer : undefined);
            const open = openIds.includes(turn.id);
            return (
              <div key={turn.id} className="flex flex-col gap-5">
                <div className="max-w-[680px] rounded-xl border border-line bg-surface p-6">
                  <p className="flex items-center gap-2 text-xs text-ink-secondary">
                    <span className="size-2 rounded-full bg-violet" aria-hidden />
                    Interviewer
                    {turn.followUp && (
                      <span className="rounded-sm border border-primary/40 px-2 py-0.5 font-semibold text-primary">
                        Follow-up
                      </span>
                    )}
                  </p>
                  <p className="mt-3 text-lg">{turn.question}</p>
                </div>
                {answer && (
                  <p className="ml-auto max-w-[620px] whitespace-pre-wrap break-words rounded-xl border border-primary/30 bg-primary/5 p-5 text-sm">
                    {answer}
                  </p>
                )}
                {turn.evalStatus === 'skipped' && <p className="text-sm text-ink-muted">Question skipped</p>}
                {turn.feedback && turn.id === holdId && (
                  <FeedbackCard feedback={turn.feedback} onContinue={() => setHoldId(null)} />
                )}
                {turn.feedback && turn.id !== holdId && (
                  <>
                    <button
                      type="button"
                      aria-expanded={open}
                      onClick={() => setOpenIds((ids) => (open ? ids.filter((x) => x !== turn.id) : [...ids, turn.id]))}
                      className="flex flex-wrap justify-between gap-3 rounded-lg border border-line px-5 py-4 text-sm"
                    >
                      <span className="text-ink-secondary">Feedback ready for question {turn.seq}</span>
                      <span className="text-primary">{open ? 'Hide feedback' : 'View feedback'}</span>
                    </button>
                    {open && <FeedbackCard feedback={turn.feedback} />}
                  </>
                )}
              </div>
            );
          })}

          {(busy || waiting) && (
            <p role="status" className="rounded-lg border border-line bg-surface-raised p-4 text-sm text-ink-secondary">
              <span className="mr-2 inline-block size-2 rounded-full bg-primary motion-safe:animate-pulse" aria-hidden />
              {busy?.label ?? 'Working on it'}... this can take a minute or two.
            </p>
          )}
          {notice && (
            <p role="alert" className="text-sm text-danger">
              {notice}
            </p>
          )}
          {loadError && (
            <p role="alert" className="text-sm text-danger">
              {loadError} Refresh the page to try again.
            </p>
          )}
          {!online && (
            <p role="alert" className="rounded-lg border border-warning/40 bg-warning/10 p-4 text-sm">
              You are offline. Your draft is kept on this device.
            </p>
          )}

          {free && current?.evalStatus === 'failed' && (
            <div className="rounded-xl border border-danger/40 bg-danger/5 p-6">
              <h2 className="font-semibold">We couldn&rsquo;t review that answer</h2>
              <p className="mt-2 text-sm text-ink-secondary">Your answer is saved. Try again or skip this question.</p>
              <div className="mt-4 flex gap-3">
                <Button disabled={!online} onClick={() => void send(current, current.answer ?? '')}>
                  Try again
                </Button>
                <Button variant="secondary" disabled={!online} onClick={skip}>
                  Skip question
                </Button>
              </div>
            </div>
          )}
          {free && current?.evalStatus === 'pending' && (
            <AnswerComposer
              key={current.id}
              turnId={current.id}
              offline={!online}
              onSubmit={(text) => void send(current, text)}
              onSkip={skip}
            />
          )}

          {!active && held < 0 && (
            <div className="rounded-xl border border-primary/30 bg-surface p-6">
              <h2 className="text-xl font-medium">Session finished</h2>
              <p className="mt-2 text-sm text-ink-secondary">The full report is the next thing we are building.</p>
              <Link to="/practice" className="mt-4 inline-block text-primary underline">
                Start another round
              </Link>
            </div>
          )}
          <div ref={end} />
        </div>

        <aside className="lg:sticky lg:top-24">
          <ClaimsSidebar claims={view.claims} />
        </aside>
      </main>
    </div>
  );
}
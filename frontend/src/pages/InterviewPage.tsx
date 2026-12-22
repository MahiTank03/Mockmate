import { AlertTriangle, RotateCcw, Square, Volume2, VolumeX, WifiOff } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { AnswerComposer } from '../components/interview/AnswerComposer';
import { ChatTurn } from '../components/interview/ChatTurn';
import { Mate } from '../components/interview/Mate';
import { Button } from '../components/ui/Button';
import { Glow } from '../components/ui/Glow';
import { Logo } from '../components/ui/Logo';
import { fetchRetries, retryQuestion } from '../lib/api/retries';
import type { RetryAttempt } from '../lib/api/retries';
import { beginInterview, fetchInterview, finishInterview, skipQuestion, submitAnswer } from '../lib/api/sessions';
import type { Interview, Turn } from '../lib/api/sessions';
import { clearDraft } from '../lib/draft';
import { reaction } from '../lib/reaction';
import type { Mood } from '../lib/reaction';
import { canListen, canSpeak, readVoicePref, saveVoicePref, speak, stopSpeaking } from '../lib/voice';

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

const byTurn = (list: RetryAttempt[]): Record<string, RetryAttempt> =>
  Object.fromEntries(list.map((a) => [a.turnId, a]));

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

function Working({ label }: { label: string }) {
  return (
    <div role="status" className="rounded-2xl border border-line bg-surface p-5">
      <p className="flex items-center gap-3 text-sm text-ink-secondary">
        <span className="flex gap-1.5" aria-hidden>
          {[0, 250, 500].map((delay) => (
            <span
              key={delay}
              style={{ animationDelay: `${delay}ms` }}
              className="size-2 rounded-full bg-primary motion-safe:animate-pulse"
            />
          ))}
        </span>
        {label}. This can take a minute or two.
      </p>
      <div aria-hidden className="mt-4 space-y-2">
        <div className="h-3 w-11/12 rounded-full bg-line motion-safe:animate-pulse" />
        <div className="h-3 w-8/12 rounded-full bg-line motion-safe:animate-pulse" />
      </div>
    </div>
  );
}

export default function InterviewPage() {
  const { id = '' } = useParams();
  const [view, setView] = useState<Interview | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState<{ label: string; answer?: string } | null>(null);
  const [holdId, setHoldId] = useState<string | null>(null);
  const [retries, setRetries] = useState<Record<string, RetryAttempt>>({});
  const [retryingId, setRetryingId] = useState<string | null>(null);
  const sendIds = useRef<Record<string, string>>({});
  const top = useRef<HTMLDivElement>(null);
  const online = useOnline();
  const supported = canSpeak();
  const [voice, setVoice] = useState(readVoicePref);
  const [speaking, setSpeaking] = useState(false);
  const [blocked, setBlocked] = useState(false);
  const [listening, setListening] = useState(false);
  const voiceOn = voice && supported;
  const sayText = useRef('');

  useEffect(() => {
    let live = true;
    load(id)
      .then((v) => live && setView(v))
      .catch((e) => live && setLoadError(messageOf(e)));
    return () => {
      live = false;
    };
  }, [id]);

  // Retries made earlier in this session (for example before a page reload).
  useEffect(() => {
    let live = true;
    fetchRetries(id)
      .then((r) => live && setRetries(byTurn(r.retries)))
      .catch(() => undefined);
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

  // Bring the question in focus to the top of the screen.
  const focusId = holdId ?? (view?.status === 'active' ? view.turns[view.turns.length - 1]?.id : undefined);
  useEffect(() => {
    top.current?.scrollIntoView?.({ block: 'start' });
  }, [focusId]);

  // Scroll to the retry box when it opens, and to the comparison when it appears.
  useEffect(() => {
    if (retryingId) document.getElementById('retry-box')?.scrollIntoView?.({ block: 'center' });
  }, [retryingId]);
  const comparedId = holdId && retries[holdId] ? holdId : null;
  useEffect(() => {
    if (comparedId) document.getElementById('retry-compare')?.scrollIntoView?.({ block: 'nearest' });
  }, [comparedId]);

  // What the robot says: a reaction while feedback is held, otherwise the open question.
  const lastTurn = view?.turns[view.turns.length - 1];
  const heldTurn = view?.turns.find((t) => t.id === holdId);
  const reacting = heldTurn?.feedback ? reaction(heldTurn.feedback) : null;
  const asking =
    view?.status === 'active' && view.state === 'AWAITING_ANSWER' && !busy && !holdId && lastTurn?.evalStatus === 'pending';
  const speakKey = !voiceOn ? null : reacting && holdId ? `r:${holdId}` : asking && lastTurn ? `q:${lastTurn.id}` : null;
  const speakText = reacting ? reacting.line : (lastTurn?.question ?? '');

  useEffect(() => {
    sayText.current = speakText;
  });

  const say = useCallback((text: string) => {
    setBlocked(false);
    speak(text, {
      onStart: () => setSpeaking(true),
      onEnd: () => setSpeaking(false),
      onBlocked: () => {
        setSpeaking(false);
        setBlocked(true);
      },
    });
  }, []);

  useEffect(() => {
    if (!speakKey) return;
    say(sayText.current);
    return () => {
      stopSpeaking();
      setSpeaking(false);
    };
  }, [speakKey, say]);

  function toggleVoice() {
    const next = !voice;
    setVoice(next);
    saveVoicePref(next);
    if (!next) {
      stopSpeaking();
      setSpeaking(false);
    }
  }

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
    if (!next) return;
    const saved = next.turns.find((t) => t.id === turn.id);
    if (saved?.answer) clearDraft(turn.id);
    if (saved?.evalStatus === 'scored') {
      setHoldId(turn.id);
    }
  }

  /** The second attempt at a question that was already reviewed. */
  async function sendRetry(turn: Turn, text: string) {
    const sendId = (sendIds.current[`retry-${turn.id}`] ??= crypto.randomUUID());
    setBusy({ label: 'Reviewing your retry' });
    setNotice(null);
    try {
      const attempt = await retryQuestion(id, turn.id, text, sendId);
      setRetries((prev) => ({ ...prev, [turn.id]: attempt }));
      clearDraft(`retry-${turn.id}`);
      setRetryingId(null);
    } catch (e) {
      setNotice(messageOf(e));
      try {
        // The server may know about a retry we missed, for example "already retried".
        const fresh = byTurn((await fetchRetries(id)).retries);
        setRetries(fresh);
        if (fresh[turn.id]) setRetryingId(null);
      } catch {
        // The message above is enough.
      }
    } finally {
      setBusy(null);
    }
  }

  function skip() {
    void run('Writing the next question', () => skipQuestion(id));
  }

  function endSession() {
    if (!window.confirm('End this session now?')) return;
    setHoldId(null);
    setRetryingId(null);
    void run('Ending the session', () => finishInterview(id));
  }

  if (!view) {
    return (
      <div className="relative isolate grid min-h-screen place-items-center px-5 text-center">
        <Glow />
        {loadError ? (
          <div>
            <p role="alert">{loadError}</p>
            <Link to="/practice" className="mt-4 inline-block text-primary underline">
              Back to Practice
            </Link>
          </div>
        ) : (
          <div className="w-full max-w-md">
            <Working label="Preparing your first question" />
          </div>
        )}
      </div>
    );
  }

  const active = view.status === 'active';
  const current = view.turns[view.turns.length - 1];
  const held = view.turns.findIndex((t) => t.id === holdId);
  const shown = held >= 0 ? view.turns.slice(0, held + 1) : view.turns;
  const free = active && !busy && held < 0 && view.state === 'AWAITING_ANSWER';

  const mood: Mood = busy ? 'thinking' : listening ? 'listening' : (reacting?.mood ?? 'idle');
  const caption = busy
    ? busy.label === 'Reviewing your retry'
      ? 'Reviewing your retry…'
      : 'Reviewing your answer…'
    : listening
      ? 'Listening… speak now.'
      : reacting
        ? reacting.line
        : blocked
          ? 'Press Replay to hear me.'
          : speaking
            ? 'Speaking…'
            : free
              ? 'Take your time.'
              : '';
  const robot = (
    <div className="flex flex-col items-center gap-3 text-center">
      <Mate mood={mood} speaking={speaking} />
      {caption && (
        <p role="status" className="text-sm leading-snug text-ink-secondary">
          {caption}
        </p>
      )}
      {voiceOn && !busy && speakText && (
        <button
          type="button"
          onClick={() => {
            if (speaking) {
              stopSpeaking();
              setSpeaking(false);
            } else {
              say(speakText);
            }
          }}
          className="flex items-center gap-2 rounded-lg border border-line px-3 py-1.5 text-xs font-semibold text-ink-secondary transition-colors hover:border-primary/40 hover:text-ink"
        >
          {speaking ? <Square className="size-3.5" aria-hidden /> : <RotateCcw className="size-3.5" aria-hidden />}
          {speaking ? 'Stop' : 'Replay'}
        </button>
      )}
    </div>
  );

  return (
    <div className="relative isolate min-h-screen">
      <Glow />
      <header className="sticky top-0 z-20 grid min-h-[76px] grid-cols-[1fr_auto] items-center gap-4 border-b border-line bg-bg/85 px-5 py-3 backdrop-blur sm:px-10 md:grid-cols-[1fr_auto_1fr]">
        <div className="flex items-center gap-5">
          <div className="hidden sm:block"><Logo /></div>
          <div className="sm:border-l sm:border-line sm:pl-5">
            <p className="text-sm font-semibold">{roundNames[view.round] ?? view.round}</p>
            <p className="text-xs capitalize text-ink-secondary">{view.difficulty}</p>
          </div>
        </div>
        <div className="order-last col-span-2 flex items-center justify-center gap-4 md:order-none md:col-span-1">
          {view.questionNumber > 0 && (
            <>
              <p className="text-sm text-ink-secondary">
                Question {view.questionNumber} of {view.questionCount}{current?.followUp ? ' · follow-up' : ''}
              </p>
              <div className="h-1.5 w-32 overflow-hidden rounded-full bg-line sm:w-56" aria-hidden>
                <div
                  className="h-full rounded-full bg-primary transition-all duration-700"
                  style={{ width: `${(view.questionNumber / view.questionCount) * 100}%` }}
                />
              </div>
            </>
          )}
        </div>
        <div className="flex items-center gap-2 justify-self-end sm:gap-3">
          {supported && (
            <button
              type="button"
              aria-pressed={voiceOn}
              onClick={toggleVoice}
              className="flex items-center gap-2 whitespace-nowrap rounded-xl border border-line px-3 py-2 text-sm text-ink-secondary transition-colors hover:border-primary/40 sm:px-3.5"
            >
              {voiceOn ? <Volume2 className="size-4 text-primary" aria-hidden /> : <VolumeX className="size-4" aria-hidden />}
              Voice {voiceOn ? 'on' : 'off'}
            </button>
          )}
          {active ? (
            <Button variant="secondary" size="sm" className="whitespace-nowrap" disabled={!!busy} onClick={endSession}>
              End session
            </Button>
          ) : (
            <Link to="/practice" className="whitespace-nowrap text-sm text-primary underline">
              Back to Practice
            </Link>
          )}
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-[1100px] flex-col gap-5 px-5 pb-16 pt-8 sm:px-10">
        {shown.map((turn) => {
          const isHeld = turn.id === holdId;
          const canRetry =
            active && !busy && isHeld && turn.evalStatus === 'scored' && !retries[turn.id] && retryingId !== turn.id;
          return (
            <div key={turn.id} ref={turn.id === focusId ? top : undefined} className="scroll-mt-28">
              <ChatTurn
                turn={turn}
                focused={turn.id === focusId}
                pendingAnswer={turn.id === current?.id ? busy?.answer : undefined}
                onContinue={
                  isHeld
                    ? () => {
                        setHoldId(null);
                        setRetryingId(null);
                      }
                    : undefined
                }
                lead={turn.id === focusId ? robot : undefined}
                attempt={retries[turn.id]}
                onRetry={canRetry ? () => setRetryingId(turn.id) : undefined}
                retryBox={
                  isHeld && retryingId === turn.id && !retries[turn.id] && !busy ? (
                    <div id="retry-box" className="scroll-mt-28">
                      <p className="mb-3 text-sm text-ink-secondary">
                        Try this question again. Use the feedback above to make your answer stronger.
                      </p>
                      <AnswerComposer
                        key={`retry-${turn.id}`}
                        turnId={`retry-${turn.id}`}
                        offline={!online}
                        submitLabel="Submit retry"
                        skipLabel="Cancel"
                        onSubmit={(text) => void sendRetry(turn, text)}
                        onSkip={() => setRetryingId(null)}
                        mic={voiceOn && canListen()}
                        onListening={setListening}
                      />
                    </div>
                  ) : undefined
                }
              />
            </div>
          );
        })}

        {(busy || waiting) && <Working label={busy?.label ?? 'Working on it'} />}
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

        {free && current?.evalStatus === 'failed' && (
          <div className="rounded-2xl border border-danger/40 bg-danger/10 p-6">
            <h2 className="flex items-center gap-3 font-semibold">
              <AlertTriangle className="size-5 text-danger" aria-hidden />
              We couldn&rsquo;t review that answer
            </h2>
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

        {!active && held < 0 && (
          <div className="rounded-2xl border border-primary/40 bg-surface p-8 text-center shadow-glow motion-safe:animate-fade-up">
            <h2 className="text-3xl font-medium tracking-heading">Session finished</h2>
            <p className="mt-2 text-sm text-ink-secondary">Your report is ready.</p>
            <Link to={`/session/${id}/report`} className="mt-5 mr-5 inline-block font-semibold text-primary underline">
              View your report
            </Link>
            <Link to="/practice" className="mt-5 inline-block text-primary underline">
              Start another round
            </Link>
          </div>
        )}

        {(free || !online) && (
          <div className="space-y-3">
            {!online && (
              <p role="alert" className="flex items-center gap-3 rounded-xl border border-warning/40 bg-surface p-4 text-sm">
                <WifiOff className="size-4 shrink-0 text-warning" aria-hidden />
                You are offline. Your draft is kept on this device.
              </p>
            )}
            {free && current?.evalStatus === 'pending' && (
              <AnswerComposer
                key={current.id}
                turnId={current.id}
                offline={!online}
                onSubmit={(text) => void send(current, text)}
                onSkip={skip}
                mic={voiceOn && canListen()}
                onListening={setListening}
              />
            )}
          </div>
        )}
      </main>
    </div>
  );
}
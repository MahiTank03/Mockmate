import { ArrowRight, Mic, Square } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { readDraft, saveDraft } from '../../lib/draft';
import { createRecognizer, micMessage, stopSpeaking } from '../../lib/voice';
import type { Recognition } from '../../lib/voice';
import { Button } from '../ui/Button';

interface Props {
  turnId: string;
  offline: boolean;
  onSubmit: (text: string) => void;
  onSkip: () => void;
  /** Show the microphone button. */
  mic?: boolean;
  onListening?: (listening: boolean) => void;
  skipLabel?: string;
  submitLabel?: string;
}

export function AnswerComposer({
  turnId,
  offline,
  onSubmit,
  onSkip,
  mic = false,
  onListening,
  skipLabel = 'Skip question',
  submitLabel = 'Submit answer',
}: Props) {
  const [text, setText] = useState(() => readDraft(turnId));
  const [listening, setListening] = useState(false);
  const [micNote, setMicNote] = useState('');
  const recognition = useRef<Recognition | null>(null);
  const ready = text.trim().length > 0 && !offline;

  // Stop the microphone if the screen goes away.
  useEffect(() => () => recognition.current?.stop(), []);

  function change(value: string) {
    const next = value.slice(0, 2000);
    setText(next);
    saveDraft(turnId, next);
  }

  function toggleMic() {
    if (listening) {
      recognition.current?.stop();
      return;
    }
    const r = createRecognizer();
    if (!r) return;
    stopSpeaking(); // The microphone must not hear the robot.
    const start = text ? `${text.trimEnd()} ` : '';
    r.onresult = (e) => {
      let spoken = '';
      for (let i = 0; i < e.results.length; i++) spoken += e.results[i][0].transcript;
      change(start + spoken.trim());
    };
    r.onerror = (e) => setMicNote(micMessage(e.error));
    r.onend = () => {
      setListening(false);
      onListening?.(false);
    };
    setMicNote('');
    try {
      r.start();
    } catch {
      setMicNote(micMessage('other'));
      return;
    }
    recognition.current = r;
    setListening(true);
    onListening?.(true);
  }

  function send() {
    if (ready) onSubmit(text.trim());
  }

  return (
    <div className="rounded-2xl border border-primary/40 bg-surface p-5 shadow-glow sm:p-6">
      <textarea
        aria-label="Your answer"
        rows={9}
        maxLength={2000}
        value={text}
        placeholder="Type your answer..."
        onChange={(e) => change(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) send();
        }}
        className="w-full resize-y rounded-xl border border-line-strong bg-surface-raised p-4 text-base leading-relaxed text-ink outline-none transition-colors focus:border-primary"
      />
      {micNote && (
        <p role="alert" className="mt-3 text-sm text-warning">
          {micNote}
        </p>
      )}
      <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-4">
          {mic && (
            <button
              type="button"
              disabled={offline}
              aria-pressed={listening}
              onClick={toggleMic}
              className={`flex items-center gap-2 rounded-xl border px-4 py-2.5 text-sm font-semibold transition-colors disabled:opacity-50 ${
                listening ? 'border-danger/60 bg-danger/10 text-danger' : 'border-primary/40 bg-primary/10 text-primary hover:bg-primary/20'
              }`}
            >
              {listening ? <Square className="size-4" aria-hidden /> : <Mic className="size-4" aria-hidden />}
              {listening ? 'Stop speaking' : 'Speak your answer'}
            </button>
          )}
          <p className="text-sm text-ink-secondary">
            {text ? 'Draft saved · ' : ''}
            <span className="font-mono">{text.length} / 2000</span>
          </p>
        </div>
        <div className="flex items-center gap-3">
          <span className="hidden text-sm text-ink-muted sm:inline">Ctrl + Enter to send</span>
          <Button variant="ghost" disabled={offline && skipLabel === 'Skip question'} onClick={onSkip}>
            {skipLabel}
          </Button>
          <Button size="lg" disabled={!ready} onClick={send}>
            {submitLabel}
            <ArrowRight className="size-4" aria-hidden />
          </Button>
        </div>
      </div>
    </div>
  );
}
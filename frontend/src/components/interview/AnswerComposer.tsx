import { ArrowRight } from 'lucide-react';
import { useState } from 'react';
import { readDraft, saveDraft } from '../../lib/draft';
import { Button } from '../ui/Button';

interface Props {
  turnId: string;
  offline: boolean;
  onSubmit: (text: string) => void;
  onSkip: () => void;
}

export function AnswerComposer({ turnId, offline, onSubmit, onSkip }: Props) {
  const [text, setText] = useState(() => readDraft(turnId));
  const ready = text.trim().length > 0 && !offline;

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
        onChange={(e) => {
          setText(e.target.value);
          saveDraft(turnId, e.target.value);
        }}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) send();
        }}
        className="w-full resize-y rounded-xl border border-line-strong bg-surface-raised p-4 text-base leading-relaxed text-ink outline-none transition-colors focus:border-primary"
      />
      <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-ink-secondary">
          {text ? 'Draft saved · ' : ''}
          <span className="font-mono">{text.length} / 2000</span>
        </p>
        <div className="flex items-center gap-3">
          <span className="hidden text-sm text-ink-muted sm:inline">Ctrl + Enter to send</span>
          <Button variant="ghost" disabled={offline} onClick={onSkip}>
            Skip question
          </Button>
          <Button size="lg" disabled={!ready} onClick={send}>
            Submit answer
            <ArrowRight className="size-4" aria-hidden />
          </Button>
        </div>
      </div>
    </div>
  );
}
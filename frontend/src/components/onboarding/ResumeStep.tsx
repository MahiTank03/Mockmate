import { AlertTriangle, ArrowRight, Check, FileText } from 'lucide-react';
import { useEffect, useState } from 'react';
import { finishOnboarding } from '../../lib/api/auth';
import type { Me } from '../../lib/api/auth';
import { ApiError } from '../../lib/api/client';
import { fetchCurrentResume, uploadResume, validateResumeFile } from '../../lib/api/resumes';
import { Button } from '../ui/Button';
import { ResumeDropzone } from './ResumeDropzone';
import { cardClass, secondaryButton } from './styles';

type Phase =
  | { kind: 'loading' }
  | { kind: 'idle' }
  | { kind: 'uploading'; name: string; percent: number }
  | { kind: 'done'; name: string | null };

function messageFrom(err: unknown): string {
  return err instanceof ApiError ? err.message : 'Something went wrong. Try again.';
}

export function ResumeStep({ onBack, onFinished }: { onBack: () => void; onFinished: (me: Me) => void }) {
  const [phase, setPhase] = useState<Phase>({ kind: 'loading' });
  const [error, setError] = useState<string | null>(null);
  const [finishing, setFinishing] = useState(false);

  useEffect(() => {
    let active = true;
    fetchCurrentResume()
      .then((resume) => {
        if (active) setPhase(resume ? { kind: 'done', name: null } : { kind: 'idle' });
      })
      .catch(() => {
        if (active) setPhase({ kind: 'idle' });
      });
    return () => {
      active = false;
    };
  }, []);

  async function onFile(file: File) {
    const problem = validateResumeFile(file);
    if (problem) {
      setError(problem);
      return;
    }
    const before = phase;
    setError(null);
    setPhase({ kind: 'uploading', name: file.name, percent: 0 });
    try {
      await uploadResume(file, (percent) => setPhase({ kind: 'uploading', name: file.name, percent }));
      setPhase({ kind: 'done', name: file.name });
    } catch (err) {
      setError(messageFrom(err));
      // A failed upload keeps the old resume (the server only replaces it after a good upload).
      setPhase(before.kind === 'done' ? before : { kind: 'idle' });
    }
  }

  async function finish() {
    setFinishing(true);
    setError(null);
    try {
      onFinished(await finishOnboarding());
    } catch (err) {
      setError(messageFrom(err));
      setFinishing(false);
    }
  }

  const done = phase.kind === 'done';
  const busy = phase.kind === 'loading' || phase.kind === 'uploading' || finishing;

  return (
    <section className={cardClass}>
      <span className="grid size-12 place-items-center rounded-lg bg-primary/15 text-primary">
        <FileText className="size-6" aria-hidden />
      </span>
      <h1 className="mt-5 text-4xl font-medium tracking-heading">Upload your resume</h1>
      <p className="mt-2 text-ink-secondary">Upload a PDF resume. Your questions will be built from it.</p>

      <div className="mt-8">
        <ResumeDropzone onFile={(file) => void onFile(file)} disabled={busy} />
      </div>

      {phase.kind === 'uploading' && (
        <div className="mt-5 rounded-lg border border-line bg-surface-raised p-4">
          <div className="flex items-center justify-between gap-3">
            <p className="flex min-w-0 items-center gap-3 font-semibold">
              <FileText className="size-4 shrink-0 text-violet" aria-hidden />
              <span className="truncate">{phase.name}</span>
            </p>
            <span className="font-mono text-sm text-primary">{phase.percent}%</span>
          </div>
          <div
            role="progressbar"
            aria-label="Resume upload progress"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={phase.percent}
            className="mt-3 h-1.5 rounded-full bg-line"
          >
            <div
              className="h-full rounded-full bg-primary transition-all duration-300"
              style={{ width: `${phase.percent}%` }}
            />
          </div>
          <p className="mt-2 text-sm text-ink-secondary">
            {phase.percent >= 100 ? 'Reading your resume...' : 'Uploading...'}
          </p>
        </div>
      )}

      {phase.kind === 'done' && (
        <div role="status" className="mt-5 flex items-start gap-3 rounded-lg border border-success/40 bg-success/5 p-4">
          <span className="grid size-9 shrink-0 place-items-center rounded-sm bg-success/15 text-success">
            <Check className="size-4" aria-hidden />
          </span>
          <div className="min-w-0">
            <p className="truncate font-semibold">{phase.name ?? 'Your resume'}</p>
            <p className="text-sm text-ink-secondary">Uploaded. Upload another PDF above to replace it.</p>
          </div>
        </div>
      )}

      <p className="mt-5 flex items-start gap-3 rounded-lg border border-warning/40 bg-warning/5 px-4 py-3 text-sm text-ink-secondary">
        <AlertTriangle className="mt-0.5 size-4 shrink-0 text-warning" aria-hidden />
        Scanned PDF? We read clear scans too, but a blurry one can come out wrong, so check every field. Or press &ldquo;Skip for now&rdquo; and type your details in by hand on the Resume page.
      </p>

      {error && (
        <p role="alert" className="mt-5 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
          {error}
        </p>
      )}

      <div className="mt-8 flex flex-wrap items-center justify-between gap-3">
        <button type="button" onClick={onBack} disabled={busy} className={secondaryButton}>
          Back
        </button>
        <div className="flex items-center gap-3">
          {!done && (
            <button type="button" onClick={() => void finish()} disabled={busy} className={secondaryButton}>
              Skip for now
            </button>
          )}
          <Button type="button" size="lg" loading={finishing} disabled={!done || busy} onClick={() => void finish()}>
            <span className="flex items-center gap-2">
              Continue
              <ArrowRight className="size-4" aria-hidden />
            </span>
          </Button>
        </div>
      </div>
    </section>
  );
}
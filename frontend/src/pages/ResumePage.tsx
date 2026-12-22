import { Check, RefreshCw, Upload, X } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { ResumeDropzone } from '../components/onboarding/ResumeDropzone';
import { ClaimsPanel } from '../components/resume/ClaimsPanel';
import { ReviewForm } from '../components/resume/ReviewForm';
import { Button } from '../components/ui/Button';
import { ApiError } from '../lib/api/client';
import {
  confirmResume,
  createManualResume,
  fetchReview,
  parseResume,
  uploadResume,
  validateResumeFile,
} from '../lib/api/resumes';
import type { ResumeInfo, ResumeReview } from '../lib/api/resumes';
import { emptyDraft, firstProblem, fromDraft, toDraft } from '../lib/resumeForm';
import type { Draft } from '../lib/resumeForm';

type View =
  | { kind: 'loading' }
  | { kind: 'none' }
  | { kind: 'reading' }
  | { kind: 'error'; message: string; resumeId: string | null }
  | { kind: 'review'; id: string; status: string; flags: string[] };

function messageFrom(err: unknown): string {
  return err instanceof ApiError ? err.message : 'Something went wrong. Try again.';
}

function ResumeContent() {
  const [view, setView] = useState<View>({ kind: 'loading' });
  const [draft, setDraft] = useState<Draft>(emptyDraft);
  const [baseline, setBaseline] = useState(() => JSON.stringify(emptyDraft()));
  const [confirmed, setConfirmed] = useState(false);
  const [confirmRun, setConfirmRun] = useState(0);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [replacing, setReplacing] = useState(false);
  const [manualBusy, setManualBusy] = useState(false);
  const [manualError, setManualError] = useState<string | null>(null);
  const alive = useRef(true);
  const started = useRef(false);

  useEffect(() => {
    alive.current = true;
    return () => {
      alive.current = false;
    };
  }, []);

  const showReview = useCallback((review: ResumeReview) => {
    const next = toDraft(review.data);
    setDraft(next);
    setBaseline(JSON.stringify(next));
    setConfirmed(review.confirmed);
    setReplacing(false);
    setView({ kind: 'review', id: review.id, status: review.parseStatus, flags: review.data.lowConfidence });
  }, []);

  const parse = useCallback(
    async (id: string) => {
      setView({ kind: 'reading' });
      setFormError(null);
      setNotice(null);
      try {
        const review = await parseResume(id);
        if (alive.current) showReview(review);
      } catch (err) {
        if (alive.current) setView({ kind: 'error', message: messageFrom(err), resumeId: id });
      }
    },
    [showReview],
  );

  const load = useCallback(async () => {
    setView({ kind: 'loading' });
    try {
      const review = await fetchReview();
      if (!alive.current) return;
      if (!review) {
        setView({ kind: 'none' });
        return;
      }
      if (review.parseStatus === 'pending') {
        await parse(review.id);
        return;
      }
      showReview(review);
    } catch (err) {
      if (alive.current) setView({ kind: 'error', message: messageFrom(err), resumeId: null });
    }
  }, [parse, showReview]);

  useEffect(() => {
    if (started.current) return; // React runs effects twice in development. One AI call is enough.
    started.current = true;
    void load();
  }, [load]);

  const dirty = JSON.stringify(draft) !== baseline;
  const problem = firstProblem(draft);
  const isReview = view.kind === 'review';
  const alreadyConfirmed = confirmed && !dirty;

  async function onConfirm() {
    if (view.kind !== 'review' || problem) return;
    setSaving(true);
    setFormError(null);
    setNotice(null);
    try {
      const review = await confirmResume(view.id, fromDraft(draft));
      if (!alive.current) return;
      showReview(review);
      setConfirmRun((n) => n + 1);
      setNotice('Resume confirmed.');
    } catch (err) {
      if (alive.current) setFormError(messageFrom(err));
    } finally {
      if (alive.current) setSaving(false);
    }
  }

  /** For a scanned PDF, or no PDF at all: an empty resume the student fills in on the form. */
  async function onManual() {
    setManualBusy(true);
    setManualError(null);
    try {
      const review = await createManualResume();
      if (alive.current) showReview(review);
    } catch (err) {
      if (alive.current) setManualError(messageFrom(err));
    } finally {
      if (alive.current) setManualBusy(false);
    }
  }

  return (
    <div>
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-4xl font-medium tracking-heading sm:text-5xl">{isReview ? 'Check your resume' : 'Your resume'}</h1>
          <p className="mt-3 text-ink-secondary">
            {isReview
              ? "Fix anything we got wrong. You'll only be tested on what you confirm."
              : 'Upload a PDF resume and we will read it for you.'}
          </p>
        </div>
        {isReview && (
          <div className="sm:text-right">
            <Button
              size="lg"
              loading={saving}
              disabled={saving || Boolean(problem) || alreadyConfirmed}
              icon={<Check className="size-4" aria-hidden />}
              onClick={() => void onConfirm()}
            >
              {alreadyConfirmed ? 'Confirmed' : 'Confirm resume'}
            </Button>
            {problem && !alreadyConfirmed && <p className="mt-2 text-sm text-ink-secondary">{problem.message}</p>}
          </div>
        )}
      </div>

      {view.kind === 'loading' && (
        <><div role="status" aria-label="Loading your resume" className="mt-8 grid gap-6 lg:grid-cols-[minmax(0,1fr)_340px]"><div className="h-[420px] rounded-xl border border-line bg-surface motion-safe:animate-pulse" /><div className="h-48 rounded-xl border border-line bg-surface motion-safe:animate-pulse" /></div><p className="sr-only">
          Loading...</p></>
      )}

      {view.kind === 'none' && (
        <>
          <UploadPanel onUploaded={(info) => void parse(info.id)} />
          <section className="mt-6 rounded-xl border border-line bg-surface p-6">
            <h2 className="text-lg font-semibold tracking-heading">No PDF, or a scanned one?</h2>
            <p className="mt-2 text-sm leading-relaxed text-ink-secondary">
              Type your education, skills and projects in yourself. It takes a few minutes.
            </p>
            <Button variant="secondary" className="mt-4" loading={manualBusy} onClick={() => void onManual()}>
              Enter my details manually
            </Button>
            {manualError && (
              <p role="alert" className="mt-4 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
                {manualError}
              </p>
            )}
          </section>
        </>
      )}

      {view.kind === 'reading' && (
        <div role="status" className="mt-10 rounded-xl border border-primary/30 bg-surface px-6 py-14 text-center">
          <span className="mx-auto block size-10 animate-spin rounded-full border-2 border-primary border-t-transparent motion-reduce:animate-none" aria-hidden />
          <p className="mt-6 text-xl font-medium">Reading your resume...</p>
          <p className="mt-2 text-ink-secondary">This can take up to a minute. Please keep this page open.</p>
        </div>
      )}

      {view.kind === 'error' && (
        <div className="mt-10 rounded-xl border border-danger/40 bg-danger/5 px-6 py-10 text-center">
          <p role="alert" className="text-lg font-medium text-danger">
            {view.message}
          </p>
          <Button
            variant="secondary"
            className="mt-6"
            icon={<RefreshCw className="size-4" aria-hidden />}
            onClick={() => void (view.resumeId ? parse(view.resumeId) : load())}
          >
            Try again
          </Button>
        </div>
      )}

      {view.kind === 'review' && (
        <>
          {view.status === 'failed' && (
            <div role="status" className="mt-8 flex flex-wrap items-center justify-between gap-3 rounded-lg border border-warning/40 bg-warning/5 px-4 py-3 text-sm">
              <p className="text-ink-secondary">We couldn&rsquo;t read your resume automatically. Fill in the details below.</p>
              <Button
                variant="secondary"
                size="sm"
                icon={<RefreshCw className="size-3.5" aria-hidden />}
                onClick={() => void parse(view.id)}
              >
                Try reading again
              </Button>
            </div>
          )}
          {notice && (
            <p role="status" className="mt-8 rounded-lg border border-success/40 bg-success/5 px-4 py-3 text-sm text-success">
              {notice}
            </p>
          )}
          {formError && (
            <p role="alert" className="mt-8 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
              {formError}
            </p>
          )}

          <div className="mt-6">
            <Button variant="outline" onClick={() => setReplacing((r) => !r)} icon={replacing ? <X className="size-4" aria-hidden /> : <Upload className="size-4" aria-hidden />}>
              {replacing ? 'Cancel' : 'Upload a different PDF'}
            </Button>
            {replacing && <UploadPanel onUploaded={(info) => void parse(info.id)} />}
          </div>

          <div className="mt-6 grid gap-6 lg:grid-cols-[minmax(0,1fr)_340px]">
            <ReviewForm draft={draft} onChange={setDraft} flags={view.flags} />
            <ClaimsPanel key={`${view.id}-${confirmRun}`} resumeId={view.id} confirmed={confirmed} fresh={confirmRun > 0} />
          </div>
        </>
      )}
    </div>
  );
}

/** Upload box used when there is no resume yet, or when the student wants to replace it. */
function UploadPanel({ onUploaded }: { onUploaded: (resume: ResumeInfo) => void }) {
  const [percent, setPercent] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function onFile(file: File) {
    const problem = validateResumeFile(file);
    if (problem) {
      setError(problem);
      return;
    }
    setError(null);
    setPercent(0);
    try {
      onUploaded(await uploadResume(file, setPercent));
    } catch (err) {
      setError(messageFrom(err));
      setPercent(null);
    }
  }

  return (
    <div className="mt-8">
      <ResumeDropzone onFile={(file) => void onFile(file)} disabled={percent !== null} />
      {percent !== null && (
        <div className="mt-4">
          <div
            role="progressbar"
            aria-label="Resume upload progress"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={percent}
            className="h-1.5 rounded-full bg-line"
          >
            <div className="h-full rounded-full bg-primary transition-all duration-300" style={{ width: `${percent}%` }} />
          </div>
          <p className="mt-2 text-sm text-ink-secondary">{percent >= 100 ? 'Reading your resume...' : 'Uploading...'}</p>
        </div>
      )}
      {error && (
        <p role="alert" className="mt-4 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
          {error}
        </p>
      )}
    </div>
  );
}

/** One steady wrapper, so the page fades in once and does not replay when its data arrives. */
export default function ResumePage() {
  return (
    <div className="motion-safe:animate-fade-up">
      <ResumeContent />
    </div>
  );
}

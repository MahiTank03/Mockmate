import { useState } from 'react';
import { Link } from 'react-router-dom';
import { JdStatusBadge } from '../components/jd/JdStatusBadge';
import { PracticeButton } from '../components/practice/PracticeButton';
import { Button } from '../components/ui/Button';
import { ApiError } from '../lib/api/client';
import { JD_MAX, JD_MIN, matchJd } from '../lib/api/jd';
import type { JdResult } from '../lib/api/jd';
import { gapSkills, practiceNote } from '../lib/practiceFocus';

export default function JdPage() {
  const [text, setText] = useState('');
  const [result, setResult] = useState<JdResult | null>(null);
  const [error, setError] = useState<{ code: string; message: string } | null>(null);
  const [busy, setBusy] = useState(false);

  const enough = text.trim().length >= JD_MIN;

  async function run() {
    setBusy(true);
    setError(null);
    try {
      setResult(await matchJd(text));
    } catch (err) {
      setResult(null);
      setError(
        err instanceof ApiError
          ? { code: err.code, message: err.message }
          : { code: 'unknown', message: 'Something went wrong. Try again.' },
      );
    } finally {
      setBusy(false);
    }
  }

  const focus = result ? gapSkills(result.rows) : { skills: [], total: 0 };

  return (
    <div>
      <div className="motion-safe:animate-fade-up">
        <h1 className="text-4xl font-medium tracking-heading sm:text-[40px]">Match a job description</h1>
        <p className="mt-2 text-ink-secondary">See which required skills your resume already covers.</p>
      </div>

      <section className="mt-8 rounded-xl border border-line bg-surface p-6">
        <label htmlFor="jd-text" className="block text-sm font-medium">
          Job description
        </label>
        <textarea
          id="jd-text"
          rows={10}
          maxLength={JD_MAX}
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder="Paste the whole job description here."
          className="mt-2 w-full resize-y rounded-md border border-line-strong bg-surface-raised p-4 text-[15px] leading-relaxed transition-colors focus:border-primary"
        />
        <div className="mt-2 flex flex-wrap items-center justify-between gap-3 text-sm text-ink-secondary">
          <p>
            It is sent to the AI to read the skills and is not saved. Do not paste anything private.
          </p>
          <p className="font-mono">
            {text.length} / {JD_MAX}
          </p>
        </div>
        <div className="mt-5 flex flex-wrap items-center gap-4">
          <Button size="lg" loading={busy} disabled={!enough} onClick={() => void run()}>
            Match skills
          </Button>
          {!enough && <p className="text-sm text-ink-secondary">Paste at least a few lines ({JD_MIN} characters).</p>}
        </div>
      </section>

      {busy && (
        <p role="status" className="mt-6 text-ink-secondary">
          Reading the job description. This takes a few seconds.
        </p>
      )}

      {error && (
        <div role="alert" className="mt-6 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
          <p>{error.message}</p>
          {error.code === 'resume_not_confirmed' && (
            <Link to="/resume" className="mt-2 inline-block font-semibold underline">
              Go to your resume
            </Link>
          )}
        </div>
      )}

      {result && !busy && (
        <section aria-labelledby="jd-result" className="mt-8">
          <h2 id="jd-result" className="text-2xl font-medium tracking-heading">
            Your match
          </h2>

          <dl className="mt-4 grid gap-3 sm:grid-cols-3">
            <div className="rounded-xl border border-success/40 bg-success/5 p-4">
              <dt className="text-sm text-ink-secondary">Strong matches</dt>
              <dd className="mt-1 text-3xl font-medium text-success">{result.strong}</dd>
            </div>
            <div className="rounded-xl border border-warning/40 bg-warning/5 p-4">
              <dt className="text-sm text-ink-secondary">Need practice</dt>
              <dd className="mt-1 text-3xl font-medium text-warning">{result.needsPractice}</dd>
            </div>
            <div className="rounded-xl border border-danger/40 bg-danger/5 p-4">
              <dt className="text-sm text-ink-secondary">Missing</dt>
              <dd className="mt-1 text-3xl font-medium text-danger">{result.missing}</dd>
            </div>
          </dl>

          <p className="mt-4 text-sm leading-relaxed text-ink-secondary">
            Strong match: it is on your resume and you explained it well in an interview here. Needs practice: it is on
            your resume, but you have not explained it well yet. Missing: it is not on your resume.
          </p>

          <ul className="mt-6 space-y-3">
            {result.rows.map((row) => (
              <li key={row.skill} className="flex flex-wrap items-start justify-between gap-3 rounded-xl border border-line bg-surface p-5">
                <div>
                  <h3 className="font-semibold">{row.skill}</h3>
                  <p className="mt-1 text-sm text-ink-secondary">{row.why}</p>
                </div>
                <JdStatusBadge status={row.status} />
              </li>
            ))}
          </ul>

          {focus.skills.length > 0 && (
            <div className="mt-6">
              <PracticeButton round="technical" focus={focus.skills} size="md">
                Practise these skills
              </PracticeButton>
              <p className="mt-2 text-sm text-ink-secondary">{practiceNote(focus)}</p>
            </div>
          )}

          <details className="mt-6 text-sm text-ink-secondary">
            <summary className="cursor-pointer font-medium text-ink">Skills we found on your resume</summary>
            <p className="mt-2 leading-relaxed">{result.resumeSkills.length > 0 ? result.resumeSkills.join(', ') : 'None.'}</p>
          </details>
        </section>
      )}
    </div>
  );
}
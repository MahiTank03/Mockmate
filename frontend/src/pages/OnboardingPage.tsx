import { ArrowRight, FileText, ShieldCheck, Sparkles } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Navigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { Button } from '../components/ui/Button';
import { Segmented } from '../components/ui/Segmented';
import { Stepper } from '../components/ui/Stepper';
import { TextField } from '../components/ui/TextField';
import { ONBOARDING_DONE, finishOnboarding, giveConsent, updateProfile } from '../lib/api/auth';
import type { Me } from '../lib/api/auth';
import { ApiError } from '../lib/api/client';

const STEPS = ['Profile', 'Consent', 'Resume'];

const EXPERIENCE = [
  { value: 'student', label: 'Student' },
  { value: 'fresher', label: 'Fresher' },
  { value: 'experienced', label: 'Experienced' },
];

const DIFFICULTY = [
  { value: 'beginner', label: 'Beginner' },
  { value: 'intermediate', label: 'Intermediate' },
  { value: 'advanced', label: 'Advanced' },
];

const DIFFICULTY_HELP: Record<string, string> = {
  beginner: 'Beginner focuses on what you built and the basic concepts.',
  intermediate: 'Intermediate expects trade-offs and one failure case per project.',
  advanced: 'Advanced expects deeper trade-offs and several failure cases.',
};

const cardClass = 'mt-10 rounded-xl border border-primary/30 bg-surface p-8';
const secondaryButton =
  'h-12 rounded-md border border-line-strong bg-surface-raised px-6 text-[15px] font-semibold text-ink hover:border-primary';

function messageFrom(err: unknown): string {
  return err instanceof ApiError ? err.message : 'Something went wrong. Try again.';
}

export default function OnboardingPage() {
  const { user, updateUser, logout } = useAuth();
  const [step, setStep] = useState(() => Math.min(Math.max(user?.onboardingStep ?? 1, 1), 3));

  if (!user) return <Navigate to="/login" replace />;
  if (user.onboardingStep >= ONBOARDING_DONE) return <Navigate to="/dashboard" replace />;

  function saved(me: Me, next: number) {
    updateUser(me);
    setStep(next);
  }

  return (
    <div className="min-h-screen bg-bg">
      <header className="flex items-center justify-between px-6 py-5 sm:px-14">
        <div className="flex items-center gap-2.5">
          <span className="grid size-8 place-items-center rounded-sm bg-primary text-primary-on">
            <Sparkles className="size-4" aria-hidden />
          </span>
          <span className="text-xl font-semibold tracking-heading">MockMate</span>
        </div>
        <p className="hidden text-sm text-ink-secondary sm:block">Step {step} of 3</p>
        <button
          type="button"
          onClick={() => void logout()}
          className="text-sm font-medium text-ink-secondary hover:text-ink"
        >
          Save and exit
        </button>
      </header>

      <main className="mx-auto w-full max-w-[760px] px-5 pb-16 pt-6">
        <Stepper steps={STEPS} current={step} />
        {step === 1 && <ProfileStep user={user} onSaved={(me) => saved(me, 2)} />}
        {step === 2 && <ConsentStep user={user} onBack={() => setStep(1)} onSaved={(me) => saved(me, 3)} />}
        {step === 3 && <ResumeStep onBack={() => setStep(2)} onFinished={(me) => saved(me, 3)} />}
      </main>
    </div>
  );
}

function ProfileStep({ user, onSaved }: { user: Me; onSaved: (me: Me) => void }) {
  const [displayName, setDisplayName] = useState(user.displayName ?? '');
  const [targetRole, setTargetRole] = useState(user.targetRole ?? '');
  const [experience, setExperience] = useState(user.experienceLevel ?? 'student');
  const [difficulty, setDifficulty] = useState(user.difficulty);
  const [touched, setTouched] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const roleError = touched && !targetRole.trim() ? 'Enter your target role.' : null;

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTouched(true);
    if (!targetRole.trim()) return;
    setSaving(true);
    setFormError(null);
    try {
      onSaved(await updateProfile({ displayName, targetRole, experienceLevel: experience, difficulty }));
    } catch (err) {
      setFormError(messageFrom(err));
      setSaving(false);
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate className={cardClass}>
      <h1 className="text-4xl font-medium tracking-heading">Tell us about you</h1>
      <p className="mt-2 text-ink-secondary">This shapes the questions and how hard they are.</p>

      <TextField
        id="displayName"
        label="Your name (optional)"
        autoComplete="name"
        placeholder="Enter your name"
        value={displayName}
        maxLength={80}
        onChange={(e) => setDisplayName(e.target.value)}
        className="mt-8"
      />
      <TextField
        id="targetRole"
        label="Target role"
        placeholder="For example: Backend developer"
        value={targetRole}
        maxLength={80}
        error={roleError}
        onChange={(e) => { setTargetRole(e.target.value); setFormError(null); }}
        onBlur={() => setTouched(true)}
        className="mt-6"
      />
      <Segmented
        legend="Experience level"
        name="experience"
        value={experience}
        options={EXPERIENCE}
        onChange={setExperience}
        className="mt-6"
      />
      <Segmented
        legend="Difficulty"
        name="difficulty"
        value={difficulty}
        options={DIFFICULTY}
        onChange={setDifficulty}
        helper={DIFFICULTY_HELP[difficulty]}
        className="mt-6"
      />

      {formError && (
        <p role="alert" className="mt-5 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
          {formError}
        </p>
      )}

      <div className="mt-8 flex justify-end">
        <Button type="submit" size="lg" loading={saving}>
          <span className="flex items-center gap-2">
            Continue
            <ArrowRight className="size-4" aria-hidden />
          </span>
        </Button>
      </div>
    </form>
  );
}

function ConsentStep({ user, onBack, onSaved }: { user: Me; onBack: () => void; onSaved: (me: Me) => void }) {
  const [agreed, setAgreed] = useState(user.aiConsentGiven);
  const [research, setResearch] = useState(user.researchConsent);
  const [touched, setTouched] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const agreeError = touched && !agreed ? 'Tick this box to continue.' : null;

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTouched(true);
    if (!agreed) return;
    setSaving(true);
    setFormError(null);
    try {
      onSaved(await giveConsent(true, research));
    } catch (err) {
      setFormError(messageFrom(err));
      setSaving(false);
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate className={cardClass}>
      <span className="grid size-12 place-items-center rounded-lg bg-primary/15 text-primary">
        <ShieldCheck className="size-6" aria-hidden />
      </span>
      <h1 className="mt-5 text-4xl font-medium tracking-heading">Your data, your choice</h1>
      <p className="mt-2 text-ink-secondary">Read this before you upload anything.</p>

      <ul className="mt-6 space-y-3 text-ink-secondary">
        <li>We store your resume, answers and scores so you can track progress.</li>
        <li>An external AI provider reads your resume and answer text to score it.</li>
        <li>We never sell your data.</li>
        <li>You can delete your resume, sessions or account any time in Settings.</li>
      </ul>

      <label className="mt-8 flex cursor-pointer items-start gap-3">
        <input
          type="checkbox"
          checked={agreed}
          onChange={(e) => { setAgreed(e.target.checked); setFormError(null); }}
          aria-describedby={agreeError ? 'agree-error' : undefined}
          className="mt-0.5 size-5 accent-[rgb(var(--primary))]"
        />
        <span className="text-ink">I understand and agree that an external AI provider processes my resume and answers.</span>
      </label>
      {agreeError && (
        <p id="agree-error" role="alert" className="mt-2 text-sm text-danger">{agreeError}</p>
      )}

      <label className="mt-5 flex cursor-pointer items-start gap-3">
        <input
          type="checkbox"
          checked={research}
          onChange={(e) => setResearch(e.target.checked)}
          className="mt-0.5 size-5 accent-[rgb(var(--primary))]"
        />
        <span className="text-ink-secondary">
          Optional: share my anonymised answers for research. Names and colleges are removed.
        </span>
      </label>

      {formError && (
        <p role="alert" className="mt-5 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
          {formError}
        </p>
      )}

      <div className="mt-8 flex items-center justify-between">
        <button type="button" onClick={onBack} className={secondaryButton}>Back</button>
        <Button type="submit" size="lg" loading={saving}>
          <span className="flex items-center gap-2">
            Continue
            <ArrowRight className="size-4" aria-hidden />
          </span>
        </Button>
      </div>
    </form>
  );
}

function ResumeStep({ onBack, onFinished }: { onBack: () => void; onFinished: (me: Me) => void }) {
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  async function finish() {
    setSaving(true);
    setFormError(null);
    try {
      onFinished(await finishOnboarding());
    } catch (err) {
      setFormError(messageFrom(err));
      setSaving(false);
    }
  }

  return (
    <section className={cardClass}>
      <span className="grid size-12 place-items-center rounded-lg bg-primary/15 text-primary">
        <FileText className="size-6" aria-hidden />
      </span>
      <h1 className="mt-5 text-4xl font-medium tracking-heading">Upload your resume</h1>
      <p className="mt-2 text-ink-secondary">
        Resume upload is not built yet. It is the next feature. For now you can finish setup and come back to it.
      </p>

      {formError && (
        <p role="alert" className="mt-5 rounded-md border border-danger/40 bg-danger/10 px-4 py-3 text-sm text-danger">
          {formError}
        </p>
      )}

      <div className="mt-8 flex items-center justify-between">
        <button type="button" onClick={onBack} className={secondaryButton}>Back</button>
        <Button type="button" size="lg" loading={saving} onClick={() => void finish()}>
          <span className="flex items-center gap-2">
            Finish setup
            <ArrowRight className="size-4" aria-hidden />
          </span>
        </Button>
      </div>
    </section>
  );
}
import { AlertTriangle, Trash2 } from 'lucide-react';
import { useEffect, useState } from 'react';
import { ApiError } from '../../lib/api/client';
import { deleteAccount, deleteAllSessions, deleteResume } from '../../lib/api/data';
import { fetchCurrentResume } from '../../lib/api/resumes';
import type { ResumeInfo } from '../../lib/api/resumes';
import { leaveToHome } from '../../lib/navigation';
import { Button } from '../ui/Button';
import { ConfirmDialog } from '../ui/ConfirmDialog';

type Kind = 'resume' | 'sessions' | 'account';

export function DangerZone() {
  // undefined = not known yet, null = the user has no resume
  const [resume, setResume] = useState<ResumeInfo | null | undefined>(undefined);
  const [dialog, setDialog] = useState<Kind | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    let live = true;
    fetchCurrentResume()
      .then((r) => {
        if (live) setResume(r);
      })
      .catch(() => {
        // Unknown: leave the button on. The server answers properly when the user confirms.
      });
    return () => {
      live = false;
    };
  }, []);

  function done(message: string) {
    setDialog(null);
    setNotice(message);
  }

  async function removeResume() {
    const current = await fetchCurrentResume();
    if (!current) {
      setResume(null);
      throw new ApiError(404, 'not_found', "You don't have a resume to delete.");
    }
    await deleteResume(current.id);
    setResume(null);
    done('Your resume, its claims and the claim results in old reports were deleted.');
  }

  async function removeSessions() {
    await deleteAllSessions();
    done('All your sessions were deleted.');
  }

  async function removeAccount(password: string) {
    await deleteAccount(password); // the server also clears the login cookie
    leaveToHome();
  }

  const noResume = resume === null;

  return (
    <section aria-labelledby="danger-heading" className="rounded-2xl border border-danger/40 bg-danger/5 p-6">
      <h2 id="danger-heading" className="flex items-center gap-3 text-xl font-medium">
        <AlertTriangle className="size-5 text-danger" aria-hidden />
        Danger zone
      </h2>

      {notice && (
        <p role="status" className="mt-4 rounded-md border border-success/40 bg-success/10 px-4 py-3 text-sm text-success">
          {notice}
        </p>
      )}

      <div className="mt-4 divide-y divide-danger/20">
        <Row
          title="Delete resume"
          text={noResume ? 'No resume uploaded.' : 'Removes the file, parsed details and claims.'}
          label="Delete resume"
          disabled={noResume}
          onClick={() => setDialog('resume')}
        />
        <Row
          title="Delete all sessions"
          text="Removes every transcript, score and report."
          label="Delete sessions"
          onClick={() => setDialog('sessions')}
        />
        <Row
          title="Delete account"
          text="Removes everything above and your login. Needs your password."
          label="Delete account"
          onClick={() => setDialog('account')}
        />
      </div>

      {dialog === 'resume' && (
        <ConfirmDialog
          title="Delete your resume?"
          confirmLabel="Yes, delete resume"
          onConfirm={removeResume}
          onClose={() => setDialog(null)}
        >
          <p>This removes:</p>
          <ul className="list-disc space-y-1 pl-5">
            <li>Your uploaded PDF file</li>
            <li>The details we read from it</li>
            <li>Your claims, and the claim results in your old reports</li>
          </ul>
          <p>
            Your sessions, scores and answers stay. Use &ldquo;Delete all sessions&rdquo; to remove those too. You can
            upload a new resume any time.
          </p>
        </ConfirmDialog>
      )}

      {dialog === 'sessions' && (
        <ConfirmDialog
          title="Delete all sessions?"
          confirmLabel="Yes, delete all sessions"
          onConfirm={removeSessions}
          onClose={() => setDialog(null)}
        >
          <p>This removes:</p>
          <ul className="list-disc space-y-1 pl-5">
            <li>Every question and answer</li>
            <li>All scores, retries and feedback</li>
            <li>Every report</li>
          </ul>
          <p>Your resume and claims stay.</p>
        </ConfirmDialog>
      )}

      {dialog === 'account' && (
        <ConfirmDialog
          title="Delete your account?"
          confirmLabel="Yes, delete my account"
          requirePassword
          onConfirm={removeAccount}
          onClose={() => setDialog(null)}
        >
          <p>This removes:</p>
          <ul className="list-disc space-y-1 pl-5">
            <li>Your login and profile</li>
            <li>Your resume and claims</li>
            <li>Every session, score and report</li>
          </ul>
          <p>This cannot be undone.</p>
        </ConfirmDialog>
      )}
    </section>
  );
}

function Row({
  title,
  text,
  label,
  disabled = false,
  onClick,
}: {
  title: string;
  text: string;
  label: string;
  disabled?: boolean;
  onClick: () => void;
}) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-4 py-5 first:pt-2 last:pb-1">
      <div>
        <p className="font-medium">{title}</p>
        <p className="mt-1 text-sm text-ink-secondary">{text}</p>
      </div>
      <Button variant="danger" disabled={disabled} icon={<Trash2 className="size-4" aria-hidden />} onClick={onClick}>
        {label}
      </Button>
    </div>
  );
}
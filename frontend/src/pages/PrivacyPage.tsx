import { Link } from 'react-router-dom';
import { LandingFooter } from '../components/landing/LandingFooter';
import { Logo } from '../components/ui/Logo';

const sections = [
  {
    title: 'What we store',
    points: [
      'Your account: email and a scrambled (hashed) form of your password.',
      'Your profile: name if you give one, target role, experience level and difficulty.',
      'Your resume PDF, the details read from it and your claims.',
      'Your interview questions, answers, scores, feedback and reports.',
      'A login cookie that keeps you signed in.',
    ],
  },
  {
    title: 'How AI uses it',
    points: [
      'An AI model reads your resume and answer text to ask questions and score answers.',
      'On the live site the AI model is run by Groq, a company in the United States. Your resume and answer text is sent there.',
      'Groq says it does not keep this text by default. It may log it for up to 30 days to fix errors or stop abuse, unless Zero Data Retention is on. We have switched Zero Data Retention on for MockMate.',
      'You can try MockMate with a made-up resume if you prefer not to use your real one.',
      'We hide contact details before the text goes to the AI. This may not catch everything.',
      'AI scores and feedback can be wrong.',
      'We log each AI call (time, model, size) to keep the service working. The log holds none of your text and is not linked to your account.',
    ],
  },
  {
    title: 'Voice',
    points: [
      'Voice is optional. You can always type.',
      'In Chrome or Edge, the browser may send your speech to an outside company, such as Google, to turn it into text.',
      'MockMate stores no audio.',
    ],
  },
  {
    title: 'How long we keep it',
    points: [
      'We keep your data until you delete it.',
      'Uploading a new resume replaces the old file. Claim results in old reports stay.',
    ],
  },
  {
    title: 'How to delete it',
    points: [
      'Delete one session from its report or from History.',
      'We keep a count of sessions started each day for the daily limit. It is removed with your account.',
      'In Settings you can delete your resume, all sessions or your whole account.',
      'Deleting your resume also removes claim results from old reports. Scores and answers stay.',
      'Deleting your account removes your login, resume, sessions and reports.',
    ],
  },
  {
    title: 'Research (optional)',
    points: [
      'Your answers are used for research only if you turn this on.',
      'Names and colleges are removed before any research use.',
      'You can turn it off any time in Settings.',
    ],
  },
];

export default function PrivacyPage() {
  return (
    <div id="home" className="min-h-screen bg-bg">
      <header className="mx-auto flex max-w-3xl items-center justify-between px-5 py-5">
        <Link to="/" aria-label="MockMate home">
          <Logo />
        </Link>
        <Link to="/" className="text-sm font-medium text-ink-secondary hover:text-ink">
          Back to home
        </Link>
      </header>

      <main className="mx-auto max-w-3xl px-5 pb-16 pt-6">
        <h1 className="text-4xl font-medium tracking-heading">Privacy notice</h1>
        <p className="mt-3 text-ink-secondary">
          MockMate is for people aged 18 or older. We never sell your data.
        </p>

        <div className="mt-8 space-y-5">
          {sections.map((s) => (
            <section key={s.title} className="rounded-2xl border border-line bg-surface p-6">
              <h2 className="text-xl font-medium">{s.title}</h2>
              <ul className="mt-4 list-disc space-y-2 pl-5 leading-relaxed text-ink-secondary">
                {s.points.map((p) => (
                  <li key={p}>{p}</li>
                ))}
              </ul>
            </section>
          ))}
        </div>
      </main>
      <LandingFooter />
    </div>
  );
}
import { Clock } from 'lucide-react';
import { Link } from 'react-router-dom';

export default function SectionPlaceholder({ title, text }: { title: string; text: string }) {
  return (
    <div>
      <h1 className="text-4xl font-medium tracking-heading sm:text-5xl">{title}</h1>
      <p className="mt-3 text-ink-secondary">{text}</p>
      <div className="mt-10 rounded-xl border border-line bg-surface px-6 py-14 text-center">
        <span className="mx-auto grid size-14 place-items-center rounded-lg bg-primary/10 text-primary">
          <Clock className="size-6" aria-hidden />
        </span>
        <p className="mt-5 text-lg font-medium">This screen is coming soon</p>
        <p className="mt-2 text-ink-secondary">It is built in a later step.</p>
        <Link to="/dashboard" className="mt-6 inline-block font-semibold text-primary hover:text-primary-hover">
          Back to dashboard
        </Link>
      </div>
    </div>
  );
}
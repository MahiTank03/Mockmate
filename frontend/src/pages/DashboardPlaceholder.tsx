import { ArrowRight, BarChart3 } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { arrowSlide, primaryLink } from '../components/landing/landingStyles';
import { firstName, greetingFor } from '../lib/userDisplay';

/** Stand-in until the real dashboard is built. Shows the empty state from the mockups. */
export default function DashboardPlaceholder() {
  const { user } = useAuth();
  const name = user ? firstName(user) : null;
  const greeting = greetingFor(new Date().getHours());

  return (
    <div>
      <h1 className="text-4xl font-medium tracking-heading sm:text-5xl">
        {greeting}
        {name && (
          <>
            , <span className="text-primary">{name}</span>
          </>
        )}
      </h1>
      <p className="mt-3 text-ink-secondary">Your progress will show up here after your first session.</p>

      <div className="mt-10 rounded-xl border border-line bg-surface px-6 py-14 text-center">
        <span className="mx-auto grid size-14 place-items-center rounded-lg bg-primary/10 text-primary">
          <BarChart3 className="size-6" aria-hidden />
        </span>
        <p className="mt-5 text-xl font-medium">Not enough data yet</p>
        <p className="mt-2 text-ink-secondary">Finish your first interview to see progress here.</p>
        <Link to="/practice" className={`${primaryLink} mt-6`}>
          Start your first interview
          <ArrowRight className={arrowSlide} aria-hidden />
        </Link>
      </div>
    </div>
  );
}
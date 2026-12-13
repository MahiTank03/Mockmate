import { Link } from 'react-router-dom';
import { useAuth } from '../../auth/AuthContext';
import { Logo } from '../ui/Logo';
import { ScrollProgress } from './ScrollProgress';
import { smallPrimaryLink } from './landingStyles';

const links = [
  { href: '#home', label: 'Home' },
  { href: '#how-it-works', label: 'How it works' },
  { href: '#rounds', label: 'Rounds' },
  { href: '#privacy', label: 'Privacy' },
];

const underline =
  'relative rounded-full px-4 py-2 text-sm font-medium text-ink-secondary transition-colors hover:text-ink ' +
  'after:absolute after:inset-x-4 after:bottom-1 after:h-px after:origin-left after:scale-x-0 after:bg-primary ' +
  'after:transition-transform after:duration-300 hover:after:scale-x-100';

export function LandingNav() {
  const { user } = useAuth();
  return (
    <header className="sticky top-0 z-30 border-b border-line/60 bg-bg/80 backdrop-blur">
      <div className="mx-auto flex h-[72px] max-w-content items-center justify-between gap-4 px-5">
        <Link to="/" aria-label="MockMate home" className="transition-opacity hover:opacity-80">
          <Logo />
        </Link>

        <nav aria-label="Main" className="hidden rounded-full border border-line bg-surface/80 p-1 md:flex">
          {links.map((link) => (
            <a key={link.href} href={link.href} className={underline}>
              {link.label}
            </a>
          ))}
        </nav>

        <div className="flex items-center gap-3">
          {user ? (
            <Link to="/dashboard" className={smallPrimaryLink}>
              Go to dashboard
            </Link>
          ) : (
            <>
              <Link to="/login" className="px-2 text-[15px] font-medium text-ink-secondary transition-colors hover:text-ink">
                Log in
              </Link>
              <Link to="/signup" className={smallPrimaryLink}>
                Start practising
              </Link>
            </>
          )}
        </div>
      </div>
      <ScrollProgress />
    </header>
  );
}
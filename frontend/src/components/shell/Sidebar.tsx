import { House, ShieldCheck } from 'lucide-react';
import { useEffect } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { Logo } from '../ui/Logo';
import { NAV_ITEMS } from './navItems';

/** Logo, the six links, a Home link and the "Your data" note. Used by the desktop sidebar and the phone drawer. */
export function SidebarContent({ onNavigate }: { onNavigate?: () => void }) {
  const { pathname } = useLocation();
  // A report belongs to History, so History stays lit while you read one.
  const onReport = /^\/session\/[^/]+\/report\/?$/.test(pathname);

  return (
    <div className="flex h-full flex-col px-4 pb-5 pt-6">
      <div className="px-2">
        <Logo />
      </div>

      <nav aria-label="Main" className="mt-10 flex flex-col gap-1.5">
        {NAV_ITEMS.map(({ to, label, Icon }, i) => (
          <NavLink
            key={to}
            to={to}
            onClick={onNavigate}
            style={{ animationDelay: `${i * 60}ms` }}
            className={({ isActive }) =>
              `group relative flex h-11 items-center gap-3 rounded-md px-4 text-[15px] font-medium transition-all duration-200 motion-safe:animate-fade-up ${
                isActive || (to === '/history' && onReport)
                  ? 'bg-primary/10 text-primary shadow-glow ring-1 ring-inset ring-primary/25 before:absolute before:inset-y-2 before:left-0 before:w-[3px] before:rounded-full before:bg-primary'
                  : 'text-ink-secondary hover:translate-x-1 hover:bg-surface-raised hover:text-ink'
              }`
            }
          >
            <Icon className="size-[18px] transition-transform duration-200 group-hover:scale-110" aria-hidden />
            {label}
          </NavLink>
        ))}
      </nav>

      <Link
        to="/"
        onClick={onNavigate}
        className="mt-4 flex h-11 items-center gap-3 border-t border-line px-4 pt-2 text-[15px] font-medium text-ink-secondary transition-colors hover:text-ink"
      >
        <House className="size-[18px]" aria-hidden />
        Home page
      </Link>

      <div className="mt-auto rounded-lg border border-line bg-surface p-4 transition-all duration-300 hover:border-primary/30 hover:shadow-glow">
        <p className="flex items-center gap-2 text-sm font-semibold">
          <ShieldCheck className="size-4 text-success" aria-hidden />
          Your data
        </p>
        <p className="mt-2 text-sm leading-relaxed text-ink-secondary">
          Resume and answers are private. Delete them any time in Settings.
        </p>
      </div>
    </div>
  );
}

/** The sidebar as a slide-over panel on small screens. Click outside or press Escape to close. */
export function MobileDrawer({ open, onClose }: { open: boolean; onClose: () => void }) {
  useEffect(() => {
    if (!open) return;
    function onKey(e: KeyboardEvent) {
      if (e.key === 'Escape') onClose();
    }
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [open, onClose]);

  if (!open) return null;
  return (
    <div className="fixed inset-0 z-40 lg:hidden">
      <button type="button" aria-label="Close menu" onClick={onClose} className="absolute inset-0 bg-black/60" />
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Menu"
        className="absolute inset-y-0 left-0 w-[272px] border-r border-line bg-surface"
      >
        <SidebarContent onNavigate={onClose} />
      </div>
    </div>
  );
}
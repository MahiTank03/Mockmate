import { ChevronDown, LogOut, Menu } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { useAuth } from '../../auth/AuthContext';
import { initialsOf } from '../../lib/userDisplay';
import { titleFor } from './navItems';

export function TopBar({ onOpenMenu }: { onOpenMenu: () => void }) {
  const { pathname } = useLocation();
  return (
    <header className="sticky top-0 z-20 flex h-[76px] items-center justify-between gap-4 border-b border-line bg-bg/80 px-5 backdrop-blur sm:px-10">
      <div className="flex items-center gap-3">
        <button
          type="button"
          onClick={onOpenMenu}
          aria-label="Open menu"
          className="grid size-10 place-items-center rounded-sm text-ink-secondary transition-colors hover:bg-surface-raised hover:text-ink lg:hidden"
        >
          <Menu className="size-5" aria-hidden />
        </button>
        <p className="text-lg font-semibold tracking-heading">{titleFor(pathname)}</p>
      </div>
      <UserMenu />
    </header>
  );
}

function UserMenu() {
  const { user, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const box = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    function onDown(e: MouseEvent) {
      if (box.current && !box.current.contains(e.target as Node)) setOpen(false);
    }
    function onKey(e: KeyboardEvent) {
      if (e.key === 'Escape') setOpen(false);
    }
    document.addEventListener('mousedown', onDown);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDown);
      document.removeEventListener('keydown', onKey);
    };
  }, [open]);

  if (!user) return null;
  const name = user.displayName ?? user.email;

  return (
    <div ref={box} className="relative">
      <button
        type="button"
        onClick={() => setOpen((o) => !o)}
        aria-label="Account menu"
        aria-expanded={open}
        aria-controls="account-menu"
        className="group flex items-center gap-3 rounded-full py-1 pl-1 pr-2 transition-colors hover:bg-surface-raised sm:pr-3"
      >
        <span
          aria-hidden
          className="grid size-10 place-items-center rounded-full border border-primary/40 bg-surface-raised text-sm font-semibold text-primary transition-shadow group-hover:shadow-glow"
        >
          {initialsOf(user)}
        </span>
        <span className="hidden text-left sm:block">
          <span className="block max-w-[180px] truncate text-sm font-semibold">{name}</span>
          {user.targetRole && <span className="block max-w-[180px] truncate text-xs text-ink-secondary">{user.targetRole}</span>}
        </span>
        <ChevronDown className={`hidden size-4 text-ink-muted transition-transform sm:block ${open ? 'rotate-180' : ''}`} aria-hidden />
      </button>

      {open && (
        <div
          id="account-menu"
          className="absolute right-0 top-[calc(100%+8px)] w-64 rounded-lg border border-line bg-surface p-2 shadow-glow"
        >
          <p className="truncate px-3 py-2 text-sm text-ink-secondary">{user.email}</p>
          <button
            type="button"
            onClick={() => void logout()}
            className="flex h-10 w-full items-center gap-2.5 rounded-sm px-3 text-sm font-medium text-ink transition-colors hover:bg-surface-raised"
          >
            <LogOut className="size-4" aria-hidden />
            Log out
          </button>
        </div>
      )}
    </div>
  );
}
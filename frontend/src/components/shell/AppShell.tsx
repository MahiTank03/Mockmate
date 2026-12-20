import { useState } from 'react';
import { Outlet } from 'react-router-dom';
import { Glow } from '../ui/Glow';
import { MobileDrawer, SidebarContent } from './Sidebar';
import { TopBar } from './TopBar';

export function AppShell() {
  const [menuOpen, setMenuOpen] = useState(false);
  return (
    <div className="relative isolate min-h-screen lg:grid lg:grid-cols-[248px_minmax(0,1fr)]">
      <Glow />
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 focus:rounded-sm focus:bg-primary focus:px-4 focus:py-2 focus:font-semibold focus:text-primary-on"
      >
        Skip to content
      </a>

      <aside className="hidden border-r border-line bg-gradient-to-b from-surface/70 to-surface/30 lg:sticky lg:top-0 lg:block lg:h-screen">
        <SidebarContent />
      </aside>
      <MobileDrawer open={menuOpen} onClose={() => setMenuOpen(false)} />

      <div className="flex min-h-screen min-w-0 flex-col">
        <TopBar onOpenMenu={() => setMenuOpen(true)} />
        <main id="main" tabIndex={-1} className="mx-auto w-full max-w-content flex-1 px-5 py-8 outline-none sm:px-10">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
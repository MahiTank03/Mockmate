import { FileText, History as HistoryIcon, Home, Layers, Settings, Target } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';

export interface NavItem {
  to: string;
  label: string;
  /** Shown in the top bar. */
  title: string;
  Icon: LucideIcon;
}

export const NAV_ITEMS: NavItem[] = [
  { to: '/dashboard', label: 'Dashboard', title: 'Dashboard', Icon: Home },
  { to: '/practice', label: 'Practice', title: 'Practice', Icon: Target },
  { to: '/resume', label: 'Resume', title: 'Resume', Icon: FileText },
  { to: '/history', label: 'History', title: 'History', Icon: HistoryIcon },
  { to: '/jd', label: 'JD matcher', title: 'Job description matcher', Icon: Layers },
  { to: '/settings', label: 'Settings', title: 'Settings', Icon: Settings },
];

export function titleFor(pathname: string): string {
  if (/^\/session\/[^/]+\/report\/?$/.test(pathname)) {
    return 'Session report';
  }
  const item = NAV_ITEMS.find((i) => pathname === i.to || pathname.startsWith(`${i.to}/`));
  return item?.title ?? 'MockMate';
}
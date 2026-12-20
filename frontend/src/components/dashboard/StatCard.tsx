import type { LucideIcon } from 'lucide-react';
import type { ReactNode } from 'react';
import { SpotlightCard } from '../ui/SpotlightCard';

interface Props {
  Icon: LucideIcon;
  label: string;
  value: ReactNode;
  note: string;
  /** Colour classes for the icon, for example "text-primary". */
  tone: string;
  soon?: boolean;
  /** Milliseconds to wait before the card fades in (use it to stagger a row). */
  delay?: number;
}

export function StatCard({ Icon, label, value, note, tone, soon, delay = 0 }: Props) {
  return (
    <SpotlightCard
      style={{ animationDelay: `${delay}ms` }}
      className={`rounded-xl border border-line bg-surface p-5 motion-safe:animate-rise ${soon ? 'opacity-70' : ''}`}
    >
      <p className="flex items-center gap-2.5 text-sm text-ink-secondary">
        <span className="grid size-8 place-items-center rounded-sm bg-surface-raised">
          <Icon className={`size-4 ${tone}`} aria-hidden />
        </span>
        {label}
      </p>
      <p className={`mt-4 font-medium tracking-heading ${soon ? 'text-2xl' : 'text-5xl'}`}>{value}</p>
      <p className="mt-2 text-sm text-ink-secondary">{note}</p>
    </SpotlightCard>
  );
}
import type { LucideIcon } from 'lucide-react';
import type { ReactNode } from 'react';

interface Props {
  Icon: LucideIcon;
  label: string;
  value: ReactNode;
  note: string;
  /** Colour classes for the icon, for example "text-primary". */
  tone: string;
  soon?: boolean;
}

export function StatCard({ Icon, label, value, note, tone, soon }: Props) {
  return (
    <div className={`rounded-xl border border-line bg-surface p-5 ${soon ? 'opacity-70' : ''}`}>
      <p className="flex items-center gap-2 text-sm text-ink-secondary">
        <Icon className={`size-4 ${tone}`} aria-hidden />
        {label}
      </p>
      <p className={`mt-4 font-medium tracking-heading ${soon ? 'text-2xl' : 'text-5xl'}`}>{value}</p>
      <p className="mt-2 text-sm text-ink-secondary">{note}</p>
    </div>
  );
}
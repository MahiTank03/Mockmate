import { AlertTriangle, Check, Circle, XCircle } from 'lucide-react';

export type ClaimStatus = 'untested' | 'supported' | 'vague' | 'contradicted';

/** Colour is never the only signal: every badge has an icon and a text label. */
const config = {
  untested: { label: 'Untested', Icon: Circle, cls: 'text-neutral border-line-strong bg-surface-raised' },
  supported: { label: 'Supported', Icon: Check, cls: 'text-success border-success/40 bg-success/10' },
  vague: { label: 'Needs more detail', Icon: AlertTriangle, cls: 'text-warning border-warning/40 bg-warning/10' },
  contradicted: { label: 'Inconsistent', Icon: XCircle, cls: 'text-danger border-danger/40 bg-danger/10' },
} as const;

export function ClaimBadge({ status }: { status: ClaimStatus }) {
  const { label, Icon, cls } = config[status];
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${cls}`}>
      <Icon className="size-3.5" aria-hidden strokeWidth={2.25} />
      {label}
    </span>
  );
}

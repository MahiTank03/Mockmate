import { AlertTriangle, Check, XCircle } from 'lucide-react';
import type { JdStatus } from '../../lib/api/jd';

const config = {
  strong: { label: 'Strong match', Icon: Check, cls: 'text-success border-success/40 bg-success/10' },
  needs_practice: { label: 'Needs practice', Icon: AlertTriangle, cls: 'text-warning border-warning/40 bg-warning/10' },
  missing: { label: 'Missing', Icon: XCircle, cls: 'text-danger border-danger/40 bg-danger/10' },
} as const;

export function JdStatusBadge({ status }: { status: JdStatus }) {
  const { label, Icon, cls } = config[status];
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold ${cls}`}>
      <Icon className="size-3.5" aria-hidden strokeWidth={2.25} />
      {label}
    </span>
  );
}
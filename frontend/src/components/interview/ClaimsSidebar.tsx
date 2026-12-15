import type { Interview } from '../../lib/api/sessions';
import { ClaimBadge } from '../ui/ClaimBadge';

export function ClaimsSidebar({ claims }: { claims: Interview['claims'] }) {
  if (claims.length === 0) return null;
  return (
    <details open className="rounded-xl border border-line bg-surface p-5">
      <summary className="cursor-pointer font-medium">Claims being tested</summary>
      <ul className="mt-3 divide-y divide-line">
        {claims.map((c) => (
          <li key={c.id} className="flex flex-wrap items-center justify-between gap-2 py-3 text-sm">
            <span className="min-w-0 flex-1">{c.text}</span>
            <ClaimBadge status={c.status} />
          </li>
        ))}
      </ul>
    </details>
  );
}
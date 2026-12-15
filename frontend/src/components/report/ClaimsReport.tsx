import { claimCardTone } from '../landing/landingStyles';
import { ClaimBadge } from '../ui/ClaimBadge';
import type { ReportClaim } from '../../lib/api/report';

export function ClaimsReport({ claims }: { claims: ReportClaim[] }) {
  const weak = claims.filter((c) => c.status === 'vague' || c.status === 'contradicted');
  const supported = claims.filter((c) => c.status === 'supported').length;
  const untested = claims.filter((c) => c.status === 'untested').length;

  const emptyText =
    claims.length === 0
      ? 'No claims were saved for this session.'
      : supported > 0
        ? 'Every claim we tested held up. Nice work.'
        : 'None of your claims were tested in this session.';

  return (
    <section aria-labelledby="claims-heading">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h2 id="claims-heading" className="text-2xl font-medium tracking-heading">
          Claims you couldn&rsquo;t defend
        </h2>
        <p className="text-sm text-ink-secondary">
          {weak.length} of {claims.length} claims
        </p>
      </div>

      {weak.length === 0 ? (
        <p className="mt-4 rounded-2xl border border-line bg-surface p-6 text-ink-secondary">{emptyText}</p>
      ) : (
        <ul className="mt-4 grid gap-4 md:grid-cols-2">
          {weak.map((c) => (
            <li key={c.text} className={`rounded-2xl border p-5 ${claimCardTone[c.status]}`}>
              <div className="flex flex-wrap items-start justify-between gap-3">
                <h3 className="font-semibold">{c.text}</h3>
                <ClaimBadge status={c.status} />
              </div>
              {c.evidence && (
                <blockquote className="mt-4 rounded-lg bg-surface-sunken px-4 py-3 font-mono text-[13px] leading-relaxed text-ink-secondary">
                  &ldquo;{c.evidence}&rdquo;
                </blockquote>
              )}
              {c.better && (
                <p className="mt-4 text-sm leading-relaxed">
                  <span className="font-semibold text-primary">Say it like this:</span> &ldquo;{c.better}&rdquo;
                </p>
              )}
            </li>
          ))}
        </ul>
      )}

      {untested > 0 && (
        <p className="mt-3 text-sm text-ink-secondary">
          {untested} {untested === 1 ? 'claim was' : 'claims were'} not tested in this session.
        </p>
      )}
    </section>
  );
}
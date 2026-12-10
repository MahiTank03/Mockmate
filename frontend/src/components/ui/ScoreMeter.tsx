/** Text band so meaning never depends on bar length or colour alone. */
export function scoreBand(value: number): string {
  if (value >= 8) return 'Strong';
  if (value >= 7) return 'Solid';
  if (value >= 4) return 'Developing';
  return 'Needs work';
}

interface Props {
  label: string;
  value: number;
  max?: number;
}

export function ScoreMeter({ label, value, max = 10 }: Props) {
  const band = scoreBand(value);
  return (
    <div className="min-w-0">
      <div className="flex items-baseline justify-between gap-3 text-sm">
        <span className="font-medium text-ink">{label}</span>
        <span className="font-mono text-xs text-ink-secondary">
          {value}/{max} · {band}
        </span>
      </div>
      <div
        role="meter"
        aria-label={label}
        aria-valuemin={0}
        aria-valuemax={max}
        aria-valuenow={value}
        aria-valuetext={`${value} out of ${max}, ${band}`}
        className="mt-2 h-1.5 overflow-hidden rounded-full bg-line"
      >
        <div className="h-full rounded-full bg-primary" style={{ width: `${(value / max) * 100}%` }} />
      </div>
    </div>
  );
}

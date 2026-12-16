const SIZE = 156;
const STROKE = 10;
const RADIUS = (SIZE - STROKE) / 2;
const CIRCLE = 2 * Math.PI * RADIUS;

export function ScoreRing({ value }: { value: number | null }) {
  const filled = value === null ? 0 : (Math.max(0, Math.min(10, value)) / 10) * CIRCLE;
  return (
    <div
      role="img"
      aria-label={value === null ? 'No score' : `Overall score ${value.toFixed(1)} out of 10`}
      className="relative size-[156px] shrink-0"
    >
      <svg viewBox={`0 0 ${SIZE} ${SIZE}`} className="size-full -rotate-90" aria-hidden>
        <circle cx={SIZE / 2} cy={SIZE / 2} r={RADIUS} fill="none" strokeWidth={STROKE} className="stroke-line" />
        <circle
          cx={SIZE / 2}
          cy={SIZE / 2}
          r={RADIUS}
          fill="none"
          strokeWidth={STROKE}
          strokeLinecap="round"
          strokeDasharray={`${filled} ${CIRCLE}`}
          className="stroke-primary"
        />
      </svg>
      <div className="absolute inset-0 grid place-content-center text-center">
        <span className="text-5xl font-medium tracking-heading">{value === null ? '–' : value.toFixed(1)}</span>
        <span className="text-xs text-ink-secondary">out of 10</span>
      </div>
    </div>
  );
}
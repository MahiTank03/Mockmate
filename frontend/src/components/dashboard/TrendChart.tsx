import type { TrendPoint } from '../../lib/api/dashboard';

const W = 640;
const H = 260;
const LEFT = 40;
const RIGHT = 16;
const TOP = 16;
const BOTTOM = 32;
const GRID = [0, 2.5, 5, 7.5, 10];

export function TrendChart({ points }: { points: TrendPoint[] }) {
  if (points.length < 2) {
    return (
      <p className="mt-6 rounded-lg border border-dashed border-line-strong p-8 text-center text-sm text-ink-secondary">
        Not enough data yet. Finish 2 sessions to see your trend.
      </p>
    );
  }

  const n = points.length;
  const x = (i: number) => LEFT + (i * (W - LEFT - RIGHT)) / (n - 1);
  const y = (v: number) => TOP + (1 - v / 10) * (H - TOP - BOTTOM);
  const line = points.map((p, i) => `${i === 0 ? 'M' : 'L'}${x(i)} ${y(p.overall)}`).join(' ');
  const area = `${line} L${x(n - 1)} ${y(0)} L${x(0)} ${y(0)} Z`;
  const summary = `Score trend over ${n} sessions, from ${points[0].overall} to ${points[n - 1].overall} out of 10.`;

  return (
    <div className="mt-4">
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label={summary} className="h-auto w-full">
        <defs>
          <linearGradient id="trend-fill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" style={{ stopColor: 'rgb(var(--primary))', stopOpacity: 0.3 }} />
            <stop offset="100%" style={{ stopColor: 'rgb(var(--primary))', stopOpacity: 0 }} />
          </linearGradient>
        </defs>
        {GRID.map((g) => (
          <g key={g}>
            <line x1={LEFT} x2={W - RIGHT} y1={y(g)} y2={y(g)} className="stroke-line" strokeWidth={1} />
            <text x={LEFT - 10} y={y(g) + 4} textAnchor="end" className="fill-ink-secondary text-[12px]">
              {g}
            </text>
          </g>
        ))}
        <path
          d={area}
          fill="url(#trend-fill)"
          className="motion-safe:animate-fade-in"
          style={{ animationDelay: '900ms' }}
        />
        <path
          d={line}
          fill="none"
          pathLength={1}
          strokeDasharray={1}
          strokeWidth={3}
          strokeLinejoin="round"
          strokeLinecap="round"
          className="stroke-primary motion-safe:animate-draw"
        />
        {points.map((p, i) => (
          <g key={p.label}>
            <circle
              cx={x(i)}
              cy={y(p.overall)}
              r={5}
              strokeWidth={2.5}
              className="fill-bg stroke-primary motion-safe:animate-fade-in"
              style={{ animationDelay: `${700 + i * 120}ms` }}
            />
            <text x={x(i)} y={H - 8} textAnchor="middle" className="fill-ink-secondary text-[12px]">
              {p.label}
            </text>
          </g>
        ))}
      </svg>
      <table className="sr-only">
        <caption>{summary}</caption>
        <thead>
          <tr>
            <th scope="col">Session</th>
            <th scope="col">Overall score</th>
          </tr>
        </thead>
        <tbody>
          {points.map((p) => (
            <tr key={p.label}>
              <td>{p.label}</td>
              <td>{p.overall}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
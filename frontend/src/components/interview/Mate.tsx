import type { Mood } from '../../lib/reaction';

interface Props {
  mood: Mood;
  speaking?: boolean;
  size?: number;
}

const CYAN = '#22d3ee';
const EYE_Y = 66;

const still = () => typeof window !== 'undefined' && !!window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;

/** Mate, the interviewer. An original robot drawn in SVG. */
export function Mate({ mood, speaking = false, size = 150 }: Props) {
  const move = !still();
  const shift = mood === 'thinking' ? 'translate(5 -5)' : undefined;
  const stroke = { stroke: CYAN, strokeWidth: 4, strokeLinecap: 'round' as const, fill: 'none' };

  const eye = (cx: number, h: number) => (
    <rect key={cx} x={cx - 6} y={EYE_Y - h / 2} width={12} height={h} rx={6} fill={CYAN}>
      {move && (
        <>
          <animate attributeName="height" values={`${h};${h};2;${h}`} keyTimes="0;0.92;0.96;1" dur="4.5s" repeatCount="indefinite" />
          <animate attributeName="y" values={`${EYE_Y - h / 2};${EYE_Y - h / 2};${EYE_Y - 1};${EYE_Y - h / 2}`} keyTimes="0;0.92;0.96;1" dur="4.5s" repeatCount="indefinite" />
        </>
      )}
    </rect>
  );

  const happyEye = (cx: number) => <path key={cx} d={`M${cx - 8} 70 Q${cx} 57 ${cx + 8} 70`} {...stroke} />;

  const eyes =
    mood === 'happy'
      ? [happyEye(64), happyEye(96)]
      : [eye(64, mood === 'listening' ? 21 : 16), eye(96, mood === 'listening' ? 21 : 16)];

  let mouth;
  if (speaking) {
    mouth = (
      <ellipse cx={80} cy={90} rx={9} ry={move ? 3 : 5} fill={CYAN}>
        {move && <animate attributeName="ry" values="2;8;3;9;2;6;2" dur="0.6s" repeatCount="indefinite" />}
      </ellipse>
    );
  } else if (mood === 'thinking') {
    mouth = [70, 80, 90].map((x, i) => (
      <circle key={x} cx={x} cy={90} r={2.6} fill={CYAN}>
        {move && <animate attributeName="opacity" values="0.2;1;0.2" dur="1.2s" begin={`${i * 0.2}s`} repeatCount="indefinite" />}
      </circle>
    ));
  } else if (mood === 'listening') {
    mouth = <ellipse cx={80} cy={90} rx={4} ry={4.5} fill={CYAN} />;
  } else if (mood === 'happy') {
    mouth = <path d="M62 84 Q80 102 98 84" {...stroke} />;
  } else if (mood === 'concerned') {
    mouth = <path d="M70 93 Q80 89 90 93" {...stroke} />;
  } else {
    mouth = <path d="M68 88 Q80 95 92 88" {...stroke} />;
  }

  const pulse = mood === 'listening' || mood === 'thinking' || speaking;

  return (
    <svg
      role="img"
      aria-label="Mate, your interviewer"
      viewBox="0 0 160 170"
      style={{ width: size, filter: 'drop-shadow(0 0 18px rgba(34,211,238,0.22))' }}
    >
      <defs>
        <linearGradient id="mate-shell" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#22344f" />
          <stop offset="1" stopColor="#111c2f" />
        </linearGradient>
      </defs>
      <g>
        {move && <animateTransform attributeName="transform" type="translate" values="0 0;0 -3;0 0" dur="3.4s" repeatCount="indefinite" />}

        <rect x={40} y={122} width={80} height={44} rx={18} fill="url(#mate-shell)" stroke={CYAN} strokeOpacity={0.35} />
        <circle cx={80} cy={144} r={5} fill={CYAN} opacity={0.85}>
          {move && <animate attributeName="opacity" values="0.4;1;0.4" dur="2.4s" repeatCount="indefinite" />}
        </circle>
        <rect x={70} y={112} width={20} height={13} rx={4} fill="#16233a" />

        <line x1={80} y1={30} x2={80} y2={15} stroke={CYAN} strokeOpacity={0.6} strokeWidth={3} strokeLinecap="round" />
        <circle cx={80} cy={12} r={5.5} fill={CYAN}>
          {move && pulse && <animate attributeName="r" values="5;7.5;5" dur="1s" repeatCount="indefinite" />}
        </circle>

        <rect x={19} y={56} width={11} height={30} rx={5.5} fill="#16233a" stroke={CYAN} strokeOpacity={0.35} />
        <rect x={130} y={56} width={11} height={30} rx={5.5} fill="#16233a" stroke={CYAN} strokeOpacity={0.35} />
        <rect x={30} y={30} width={100} height={84} rx={28} fill="url(#mate-shell)" stroke={CYAN} strokeOpacity={0.45} strokeWidth={1.5} />
        {mood === 'listening' && (
          <rect x={24} y={24} width={112} height={96} rx={33} fill="none" stroke={CYAN} strokeWidth={2} strokeOpacity={0.5}>
            {move && <animate attributeName="stroke-opacity" values="0.15;0.8;0.15" dur="1.4s" repeatCount="indefinite" />}
          </rect>
        )}
        <rect x={42} y={44} width={76} height={56} rx={20} fill="#07111f" />

        {mood === 'concerned' && (
          <>
            <path d="M54 55 L72 50" {...stroke} strokeWidth={3} />
            <path d="M106 55 L88 50" {...stroke} strokeWidth={3} />
          </>
        )}
        <g transform={shift}>{eyes}</g>
        {mouth}
      </g>
    </svg>
  );
}
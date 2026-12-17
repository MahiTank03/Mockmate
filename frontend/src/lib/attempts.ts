import type { Feedback } from './api/sessions';

export const average = (f: Feedback) => (f.correctness + f.depth + f.clarity) / 3;

const round1 = (n: number) => Math.round(n * 10) / 10;

export interface Change {
  /** Overall gain (or drop) from attempt 1 to attempt 2. */
  overall: number;
  /** For example "+3 depth". Only the scores that moved. */
  parts: string[];
}

export function compareAttempts(first: Feedback, second: Feedback): Change {
  const dims: [string, number, number][] = [
    ['correctness', first.correctness, second.correctness],
    ['depth', first.depth, second.depth],
    ['clarity', first.clarity, second.clarity],
  ];
  return {
    overall: round1(average(second) - average(first)),
    parts: dims
      .filter(([, a, b]) => round1(b - a) !== 0)
      .map(([name, a, b]) => `${b > a ? '+' : '-'}${Math.abs(round1(b - a))} ${name}`),
  };
}

export function formatDelta(n: number): string {
  return `${n > 0 ? '+' : ''}${n.toFixed(1)}`;
}
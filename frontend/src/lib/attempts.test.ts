import { describe, expect, it } from 'vitest';
import type { Feedback } from './api/sessions';
import { compareAttempts, formatDelta } from './attempts';

const fb = (correctness: number, depth: number, clarity: number): Feedback => ({
  correctness,
  depth,
  clarity,
  reason: '',
  wentWell: [],
  improve: [],
  betterOutline: '',
});

describe('compareAttempts', () => {
  it('names the scores that moved and the overall gain', () => {
    const change = compareAttempts(fb(7, 4, 8), fb(7, 7, 9));
    expect(change.parts).toEqual(['+3 depth', '+1 clarity']);
    expect(change.overall).toBe(1.3);
  });

  it('shows a drop honestly and no parts when nothing moved', () => {
    expect(compareAttempts(fb(8, 8, 8), fb(7, 8, 8)).parts).toEqual(['-1 correctness']);
    expect(compareAttempts(fb(5, 5, 5), fb(5, 5, 5)).parts).toEqual([]);
  });

  it('formats a delta with a sign', () => {
    expect(formatDelta(1.3)).toBe('+1.3');
    expect(formatDelta(-0.4)).toBe('-0.4');
    expect(formatDelta(0)).toBe('0.0');
  });
});
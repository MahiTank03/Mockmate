import { describe, expect, it } from 'vitest';
import { daysAgoText } from './relativeDay';

describe('daysAgoText', () => {
  const now = new Date('2026-12-16T12:00:00Z');

  it('says today, yesterday and N days ago', () => {
    expect(daysAgoText('2026-12-16T12:00:00Z', now)).toBe('today');
    expect(daysAgoText('2026-12-15T12:00:00Z', now)).toBe('yesterday');
    expect(daysAgoText('2026-12-14T12:00:00Z', now)).toBe('2 days ago');
  });

  it('returns null for a bad date', () => {
    expect(daysAgoText('not a date', now)).toBeNull();
  });
});
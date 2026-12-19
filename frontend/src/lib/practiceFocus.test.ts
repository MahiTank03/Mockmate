import { describe, expect, it } from 'vitest';
import type { JdRow } from './api/jd';
import { gapSkills, practiceNote } from './practiceFocus';

const row = (skill: string, status: JdRow['status']): JdRow => ({ skill, status, why: 'x' });

describe('gapSkills', () => {
  it('puts skills that need practice before missing ones and ignores strong ones', () => {
    const rows = [row('Java', 'strong'), row('Kafka', 'missing'), row('Docker', 'needs_practice'), row('AWS', 'missing')];
    expect(gapSkills(rows)).toEqual({ skills: ['Docker', 'Kafka', 'AWS'], total: 3 });
  });

  it('keeps at most 5 and still reports the total', () => {
    const rows = ['A', 'B', 'C', 'D', 'E', 'F', 'G'].map((s) => row(s, 'missing'));
    expect(gapSkills(rows)).toEqual({ skills: ['A', 'B', 'C', 'D', 'E'], total: 7 });
  });

  it('is empty when everything is a strong match', () => {
    expect(gapSkills([row('Java', 'strong')])).toEqual({ skills: [], total: 0 });
  });
});

describe('practiceNote', () => {
  it('names the skills', () => {
    expect(practiceNote({ skills: ['Docker', 'Kafka'], total: 2 })).toBe(
      'Starts a Technical round that asks about Docker, Kafka first.',
    );
  });

  it('says when only the first few are used', () => {
    expect(practiceNote({ skills: ['A', 'B', 'C', 'D', 'E'], total: 7 })).toContain('the first 5 of 7 gaps');
  });
});
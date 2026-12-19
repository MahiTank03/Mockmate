import type { JdRow } from './api/jd';

/** The server keeps at most this many focus items. */
export const MAX_FOCUS = 5;

export interface JdFocus {
  skills: string[];
  /** How many gaps there are in total, which can be more than the 5 that are used. */
  total: number;
}

/** Gaps to practise: skills on the resume that need practice first, then skills that are missing. */
export function gapSkills(rows: JdRow[]): JdFocus {
  const gaps = [
    ...rows.filter((r) => r.status === 'needs_practice'),
    ...rows.filter((r) => r.status === 'missing'),
  ].map((r) => r.skill);
  return { skills: gaps.slice(0, MAX_FOCUS), total: gaps.length };
}

/** The line under the button. It says exactly what the round will ask about. */
export function practiceNote(focus: JdFocus): string {
  const more = focus.total > focus.skills.length ? ` (the first ${focus.skills.length} of ${focus.total} gaps)` : '';
  return `Starts a Technical round that asks about ${focus.skills.join(', ')} first${more}.`;
}
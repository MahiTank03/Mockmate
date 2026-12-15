import type { Feedback } from './api/sessions';

export type Mood = 'idle' | 'listening' | 'thinking' | 'happy' | 'neutral' | 'concerned';

export interface Reaction {
  mood: 'happy' | 'neutral' | 'concerned';
  line: string;
}

/** What the interviewer says and shows after an answer. Fixed words, so nothing is invented. */
export function reaction(f: Pick<Feedback, 'correctness' | 'depth' | 'clarity'>): Reaction {
  const average = (f.correctness + f.depth + f.clarity) / 3;
  if (average >= 7.5) return { mood: 'happy', line: 'Great answer. That was clear and well explained.' };
  if (average >= 4.5) return { mood: 'neutral', line: 'Good effort. Add a little more detail and it will be even stronger.' };
  return { mood: 'concerned', line: 'That one was tough, and that is okay. Read the stronger answer, then we move on.' };
}
import { reaction } from './reaction';

describe('reaction', () => {
  it('is happy for a strong answer', () => {
    expect(reaction({ correctness: 9, depth: 8, clarity: 9 }).mood).toBe('happy');
  });
  it('is encouraging for a middle answer', () => {
    expect(reaction({ correctness: 6, depth: 4, clarity: 6 }).mood).toBe('neutral');
  });
  it('is gentle for a weak answer', () => {
    const r = reaction({ correctness: 0, depth: 0, clarity: 0 });
    expect(r.mood).toBe('concerned');
    expect(r.line).toMatch(/okay/);
  });
});
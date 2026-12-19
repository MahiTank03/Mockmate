import { describe, expect, it } from 'vitest';
import { SKILL_SUGGESTIONS, suggestSkills } from './skillSuggestions';

describe('suggestSkills', () => {
  it('suggests names that start with what was typed, most popular first', () => {
    expect(suggestSkills('ja', []).slice(0, 2)).toEqual(['Java', 'JavaScript']);
  });

  it('ignores capital letters', () => {
    expect(suggestSkills('JAVA', []).slice(0, 2)).toEqual(['Java', 'JavaScript']);
  });

  it('leaves out skills that are already on the list, however they were written', () => {
    const result = suggestSkills('ja', ['java']);
    expect(result).not.toContain('Java');
    expect(result).toContain('JavaScript');
    expect(suggestSkills('node', ['NODE.JS'])).not.toContain('Node.js');
  });

  it('finds a name even when the dots or spaces are missing', () => {
    expect(suggestSkills('nodejs', [])).toContain('Node.js');
    expect(suggestSkills('springb', [])).toContain('Spring Boot');
  });

  it('finds a name by the start of a later word', () => {
    expect(suggestSkills('boot', [])).toContain('Spring Boot');
  });

  it('handles plus and hash signs', () => {
    expect(suggestSkills('c++', [])[0]).toBe('C++');
    expect(suggestSkills('c#', [])[0]).toBe('C#');
  });

  it('suggests nothing for empty text', () => {
    expect(suggestSkills('', [])).toEqual([]);
    expect(suggestSkills('   ', [])).toEqual([]);
  });

  it('matches the middle of a word only after three letters', () => {
    expect(suggestSkills('va', [])).not.toContain('Java');
    expect(suggestSkills('ava', [])).toContain('Java');
  });

  it('gives at most the limit', () => {
    expect(suggestSkills('a', [], 3)).toHaveLength(3);
    expect(suggestSkills('a', [])).toHaveLength(6);
  });

  it('has a long list with no repeats', () => {
    const keys = SKILL_SUGGESTIONS.map((s) => s.toLowerCase().replace(/[^a-z0-9+#]/g, ''));
    expect(SKILL_SUGGESTIONS.length).toBeGreaterThan(150);
    expect(new Set(keys).size).toBe(keys.length);
  });
});
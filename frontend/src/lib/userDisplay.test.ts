import { firstName, greetingFor, initialsOf } from './userDisplay';

describe('initialsOf', () => {
  it('uses the first and last word of the name', () => {
    expect(initialsOf({ displayName: 'Mahi Tank', email: 'm@example.com' })).toBe('MT');
    expect(initialsOf({ displayName: 'Aarav Kumar Rao', email: 'a@example.com' })).toBe('AR');
  });

  it('uses one letter for a one-word name', () => {
    expect(initialsOf({ displayName: 'Test', email: 't@example.com' })).toBe('T');
  });

  it('falls back to the first letter of the email', () => {
    expect(initialsOf({ displayName: null, email: 'zoya@example.com' })).toBe('Z');
    expect(initialsOf({ displayName: '   ', email: 'zoya@example.com' })).toBe('Z');
  });
});

describe('firstName', () => {
  it('returns the first word, or null without a name', () => {
    expect(firstName({ displayName: '  Mahi Tank ', email: 'm@example.com' })).toBe('Mahi');
    expect(firstName({ displayName: null, email: 'm@example.com' })).toBeNull();
  });
});

describe('greetingFor', () => {
  it('changes at noon and at 5 pm', () => {
    expect(greetingFor(0)).toBe('Good morning');
    expect(greetingFor(11)).toBe('Good morning');
    expect(greetingFor(12)).toBe('Good afternoon');
    expect(greetingFor(16)).toBe('Good afternoon');
    expect(greetingFor(17)).toBe('Good evening');
  });
});
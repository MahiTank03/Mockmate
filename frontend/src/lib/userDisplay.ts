import type { Me } from './api/auth';

type Person = Pick<Me, 'displayName' | 'email'>;

/** "Mahi Tank" -> "Mahi". Null when the person has not given a name. */
export function firstName(user: Person): string | null {
  const name = user.displayName?.trim();
  if (!name) return null;
  return name.split(/\s+/).slice(0, 1).join('');
}

/** "Mahi Tank" -> "MT", "Test" -> "T". Falls back to the first letter of the email. */
export function initialsOf(user: Person): string {
  const name = user.displayName?.trim();
  if (name) {
    const letters = name
      .split(/\s+/)
      .map((part) => part.charAt(0))
      .filter(Boolean);
    const picked = letters.length > 1 ? [...letters.slice(0, 1), ...letters.slice(-1)] : letters.slice(0, 1);
    return picked.join('').toUpperCase();
  }
  return user.email.trim().charAt(0).toUpperCase() || '?';
}

export function greetingFor(hour: number): string {
  if (hour < 12) return 'Good morning';
  if (hour < 17) return 'Good afternoon';
  return 'Good evening';
}
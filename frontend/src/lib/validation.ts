/** Same rules as the backend, so people see mistakes before pressing the button. */
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function validateEmail(value: string): string | null {
  const email = value.trim();
  if (!email) return 'Enter your email address.';
  if (!EMAIL_PATTERN.test(email)) return 'Enter a full email, like you@example.com';
  return null;
}

export function validatePassword(value: string): string | null {
  if (value.length < 10) return 'Use at least 10 characters.';
  if (new TextEncoder().encode(value).length > 72) return 'Use a shorter password (up to 72 characters).';
  return null;
}
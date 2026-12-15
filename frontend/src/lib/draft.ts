const key = (turnId: string) => `mm-draft-${turnId}`;

export function readDraft(turnId: string): string {
  try {
    return localStorage.getItem(key(turnId)) ?? '';
  } catch {
    return '';
  }
}

export function saveDraft(turnId: string, text: string) {
  try {
    localStorage.setItem(key(turnId), text);
  } catch {
    // Storage can be blocked. The answer box still works.
  }
}

export function clearDraft(turnId: string) {
  try {
    localStorage.removeItem(key(turnId));
  } catch {
    // Nothing to do.
  }
}
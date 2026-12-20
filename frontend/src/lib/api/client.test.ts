import { afterEach, describe, expect, it, vi } from 'vitest';
import { api, SESSION_EXPIRED_EVENT } from './client';

function reply(status: number, body: unknown) {
  return Promise.resolve(
    new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } }),
  );
}

describe('api', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('announces an expired login when the server says unauthorized', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(() => reply(401, { error: { code: 'unauthorized', message: 'Please log in to continue.' } })),
    );
    const heard = vi.fn();
    window.addEventListener(SESSION_EXPIRED_EVENT, heard);
    await expect(api('/sessions/today')).rejects.toThrow('Please log in to continue.');
    window.removeEventListener(SESSION_EXPIRED_EVENT, heard);
    expect(heard).toHaveBeenCalledTimes(1);
  });

  it('stays quiet for a wrong password', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(() => reply(401, { error: { code: 'invalid_credentials', message: 'Email or password is incorrect.' } })),
    );
    const heard = vi.fn();
    window.addEventListener(SESSION_EXPIRED_EVENT, heard);
    await expect(api('/auth/login', { method: 'POST', body: {} })).rejects.toThrow('Email or password is incorrect.');
    window.removeEventListener(SESSION_EXPIRED_EVENT, heard);
    expect(heard).not.toHaveBeenCalled();
  });
});
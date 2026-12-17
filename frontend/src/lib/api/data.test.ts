import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  changePassword,
  deleteAccount,
  deleteAllSessions,
  deleteResume,
  deleteSession,
  setResearchConsent,
} from './data';

function stub() {
  return vi.spyOn(globalThis, 'fetch').mockImplementation(async () => new Response(null, { status: 204 }));
}

function sent(spy: ReturnType<typeof stub>) {
  const call = spy.mock.calls[0];
  if (!call) throw new Error('fetch was not called');
  const [url, init] = call;
  return {
    url: String(url),
    method: init?.method,
    body: init?.body ? (JSON.parse(String(init.body)) as unknown) : undefined,
  };
}

afterEach(() => vi.restoreAllMocks());

describe('settings and delete calls', () => {
  it('changes the research choice', async () => {
    const spy = vi.spyOn(globalThis, 'fetch').mockImplementation(
      async () => new Response('{}', { status: 200, headers: { 'Content-Type': 'application/json' } }),
    );
    await setResearchConsent(true);
    expect(sent(spy)).toEqual({ url: '/api/v1/me/research', method: 'PUT', body: { enabled: true } });
  });

  it('changes the password', async () => {
    const spy = stub();
    await changePassword('old one here', 'a brand new phrase');
    expect(sent(spy)).toEqual({
      url: '/api/v1/me/password',
      method: 'PUT',
      body: { currentPassword: 'old one here', newPassword: 'a brand new phrase' },
    });
  });

  it('deletes a resume by id', async () => {
    const spy = stub();
    await deleteResume('r1');
    expect(sent(spy)).toMatchObject({ url: '/api/v1/resumes/r1', method: 'DELETE' });
  });

  it('deletes all sessions, or one', async () => {
    const all = stub();
    await deleteAllSessions();
    expect(sent(all)).toMatchObject({ url: '/api/v1/sessions', method: 'DELETE' });
    vi.restoreAllMocks();

    const one = stub();
    await deleteSession('abc');
    expect(sent(one)).toMatchObject({ url: '/api/v1/sessions/abc', method: 'DELETE' });
  });

  it('sends the password for account deletion in the body', async () => {
    const spy = stub();
    await deleteAccount('correct horse battery');
    expect(sent(spy)).toEqual({ url: '/api/v1/me', method: 'DELETE', body: { password: 'correct horse battery' } });
  });
});
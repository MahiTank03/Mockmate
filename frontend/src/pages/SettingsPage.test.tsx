import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../auth/AuthContext';
import { ProtectedRoute } from '../auth/ProtectedRoute';
import { leaveToHome } from '../lib/navigation';
import SettingsPage from './SettingsPage';

vi.mock('../lib/navigation', () => ({ leaveToHome: vi.fn() }));

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const me = {
  id: '1',
  email: 'mahi@example.com',
  displayName: 'Mahi Tank',
  role: 'student',
  targetRole: 'Backend developer',
  experienceLevel: 'student',
  difficulty: 'intermediate',
  onboardingStep: 4,
  aiConsentGiven: true,
  researchConsent: false,
};
const resume = { id: 'r1', parseStatus: 'parsed', confirmed: true };
const noResume = { error: { code: 'not_found', message: "We couldn't find that.", field: null } };
const wrongPassword = { error: { code: 'wrong_password', message: 'That password is incorrect.', field: 'password' } };
const empty = () => new Response(null, { status: 204 });

type Route = (init?: RequestInit) => Response;

/** Answers each "METHOD /path" with a canned reply. Any call we did not plan for fails the test. */
function setup(overrides: Record<string, Route> = {}) {
  const routes: Record<string, Route> = {
    'GET /me': () => json(200, me),
    'GET /resumes/current': () => json(200, resume),
    ...overrides,
  };
  const spy = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const key = `${init?.method ?? 'GET'} ${String(input).replace('/api/v1', '')}`;
    const route = routes[key];
    return route ? route(init) : json(500, { error: { code: 'unplanned', message: `Unplanned call: ${key}`, field: null } });
  });
  render(
    <MemoryRouter initialEntries={['/settings']}>
      <AuthProvider>
        <Routes>
          <Route
            path="/settings"
            element={
              <ProtectedRoute>
                <SettingsPage />
              </ProtectedRoute>
            }
          />
          <Route path="/login" element={<p>Login page</p>} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );
  return spy;
}

function callsTo(spy: ReturnType<typeof setup>, method: string, suffix: string) {
  return spy.mock.calls.filter(([url, init]) => String(url).endsWith(suffix) && (init?.method ?? 'GET') === method);
}

beforeEach(() => vi.mocked(leaveToHome).mockClear());
afterEach(() => vi.restoreAllMocks());

describe('SettingsPage profile', () => {
  it('shows the current values and a locked email', async () => {
    setup();
    expect(await screen.findByLabelText('Target role')).toHaveValue('Backend developer');
    expect(screen.getByLabelText('Email')).toHaveValue('mahi@example.com');
    expect(screen.getByLabelText('Email')).toBeDisabled();
    expect(screen.getByLabelText('Difficulty')).toHaveValue('intermediate');
    expect(screen.getByRole('button', { name: 'Save changes' })).toBeDisabled();
  });

  it('saves a changed role and difficulty', async () => {
    let sent: unknown = null;
    setup({
      'PUT /me': (init) => {
        sent = JSON.parse(String(init?.body));
        return json(200, { ...me, targetRole: 'Full stack developer', difficulty: 'advanced' });
      },
    });
    const role = await screen.findByLabelText('Target role');
    await userEvent.clear(role);
    await userEvent.type(role, 'Full stack developer');
    await userEvent.selectOptions(screen.getByLabelText('Difficulty'), 'advanced');
    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }));

    expect(await screen.findByText('Saved.')).toBeInTheDocument();
    expect(sent).toEqual({
      displayName: 'Mahi Tank',
      targetRole: 'Full stack developer',
      experienceLevel: 'student',
      difficulty: 'advanced',
    });
    expect(screen.getByRole('button', { name: 'Save changes' })).toBeDisabled();
  });

  it('does not save an empty role', async () => {
    const spy = setup();
    const role = await screen.findByLabelText('Target role');
    await userEvent.clear(role);
    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }));
    expect(screen.getByText('Enter your target role.')).toBeInTheDocument();
    expect(callsTo(spy, 'PUT', '/me')).toHaveLength(0);
  });
});

describe('SettingsPage privacy', () => {
  it('turns the research choice on', async () => {
    let sent: unknown = null;
    setup({
      'PUT /me/research': (init) => {
        sent = JSON.parse(String(init?.body));
        return json(200, { ...me, researchConsent: true });
      },
    });
    const toggle = await screen.findByRole('switch', { name: /share anonymised answers/i });
    expect(toggle).toHaveAttribute('aria-checked', 'false');
    await userEvent.click(toggle);

    await waitFor(() => expect(screen.getByRole('switch', { name: /share anonymised answers/i })).toHaveAttribute('aria-checked', 'true'));
    expect(sent).toEqual({ enabled: true });
  });

  it('does not offer to download data, which is hidden for now', async () => {
    setup();
    await screen.findByLabelText('Target role');
    expect(screen.queryByText(/download my data/i)).not.toBeInTheDocument();
  });
});

describe('SettingsPage change password', () => {
  async function openDialog() {
    await userEvent.click(await screen.findByRole('button', { name: 'Change password' }));
    return screen.getByRole('dialog', { name: 'Change password' });
  }

  it('asks for both passwords before sending', async () => {
    const spy = setup();
    const dialog = await openDialog();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Change password' }));
    expect(within(dialog).getByText('Enter your current password.')).toBeInTheDocument();
    expect(within(dialog).getByText('Enter a new password.')).toBeInTheDocument();
    expect(callsTo(spy, 'PUT', '/me/password')).toHaveLength(0);
  });

  it('shows the server message under the right field', async () => {
    setup({
      'PUT /me/password': () =>
        json(400, { error: { code: 'wrong_password', message: 'That password is incorrect.', field: 'currentPassword' } }),
    });
    const dialog = await openDialog();
    await userEvent.type(within(dialog).getByLabelText('Current password'), 'not my password');
    await userEvent.type(within(dialog).getByLabelText('New password'), 'a brand new phrase 2026');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Change password' }));

    expect(await within(dialog).findByText('That password is incorrect.')).toBeInTheDocument();
    expect(screen.getByRole('dialog', { name: 'Change password' })).toBeInTheDocument();
  });

  it('closes and confirms when the password was changed', async () => {
    let sent: unknown = null;
    setup({
      'PUT /me/password': (init) => {
        sent = JSON.parse(String(init?.body));
        return empty();
      },
    });
    const dialog = await openDialog();
    await userEvent.type(within(dialog).getByLabelText('Current password'), 'correct horse battery');
    await userEvent.type(within(dialog).getByLabelText('New password'), 'a brand new phrase 2026');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Change password' }));

    expect(await screen.findByText('Password changed.')).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(sent).toEqual({ currentPassword: 'correct horse battery', newPassword: 'a brand new phrase 2026' });
  });
});

describe('SettingsPage danger zone', () => {
  it('deletes the resume only after a confirmation that names what is removed', async () => {
    const spy = setup({ 'DELETE /resumes/r1': empty });
    await userEvent.click(await screen.findByRole('button', { name: 'Delete resume' }));

    const dialog = await screen.findByRole('dialog', { name: 'Delete your resume?' });
    expect(within(dialog).getByText('Your uploaded PDF file')).toBeInTheDocument();
    expect(within(dialog).getByText(/claim results in your old reports/i)).toBeInTheDocument();
    expect(callsTo(spy, 'DELETE', '/resumes/r1')).toHaveLength(0);

    await userEvent.click(within(dialog).getByRole('button', { name: 'Yes, delete resume' }));
    expect(await screen.findByText(/your resume, its claims and the claim results/i)).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(callsTo(spy, 'DELETE', '/resumes/r1')).toHaveLength(1);
    expect(screen.getByRole('button', { name: 'Delete resume' })).toBeDisabled();
  });

  it('does nothing when the confirmation is cancelled', async () => {
    const spy = setup();
    await userEvent.click(await screen.findByRole('button', { name: 'Delete resume' }));
    await userEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(callsTo(spy, 'DELETE', '/resumes/r1')).toHaveLength(0);
  });

  it('turns the resume button off when there is no resume', async () => {
    setup({ 'GET /resumes/current': () => json(404, noResume) });
    expect(await screen.findByText('No resume uploaded.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Delete resume' })).toBeDisabled();
  });

  it('deletes all sessions after a confirmation', async () => {
    const spy = setup({ 'DELETE /sessions': empty });
    await userEvent.click(await screen.findByRole('button', { name: 'Delete sessions' }));

    const dialog = await screen.findByRole('dialog', { name: 'Delete all sessions?' });
    expect(within(dialog).getByText('Every report')).toBeInTheDocument();
    await userEvent.click(within(dialog).getByRole('button', { name: 'Yes, delete all sessions' }));

    expect(await screen.findByText('All your sessions were deleted.')).toBeInTheDocument();
    expect(callsTo(spy, 'DELETE', '/sessions')).toHaveLength(1);
  });

  it('needs the password to delete the account, then leaves the app', async () => {
    let sent: unknown = null;
    const spy = setup({
      'DELETE /me': (init) => {
        sent = JSON.parse(String(init?.body));
        return empty();
      },
    });
    await userEvent.click(await screen.findByRole('button', { name: 'Delete account' }));
    const dialog = await screen.findByRole('dialog', { name: 'Delete your account?' });

    await userEvent.click(within(dialog).getByRole('button', { name: 'Yes, delete my account' }));
    expect(within(dialog).getByRole('alert')).toHaveTextContent('Enter your password to continue.');
    expect(callsTo(spy, 'DELETE', '/me')).toHaveLength(0);

    await userEvent.type(within(dialog).getByLabelText('Your password'), 'correct horse battery');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Yes, delete my account' }));

    await waitFor(() => expect(leaveToHome).toHaveBeenCalledTimes(1));
    expect(sent).toEqual({ password: 'correct horse battery' });
    expect(callsTo(spy, 'POST', '/auth/logout')).toHaveLength(0);
  });

  it('keeps the account when the password is wrong', async () => {
    setup({ 'DELETE /me': () => json(400, wrongPassword) });
    await userEvent.click(await screen.findByRole('button', { name: 'Delete account' }));
    const dialog = await screen.findByRole('dialog', { name: 'Delete your account?' });

    await userEvent.type(within(dialog).getByLabelText('Your password'), 'not it');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Yes, delete my account' }));

    expect(await within(dialog).findByText('That password is incorrect.')).toBeInTheDocument();
    expect(leaveToHome).not.toHaveBeenCalled();
    expect(screen.getByRole('dialog', { name: 'Delete your account?' })).toBeInTheDocument();
  });
});
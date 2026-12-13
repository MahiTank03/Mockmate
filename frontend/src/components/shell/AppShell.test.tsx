import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../../auth/AuthContext';
import { ProtectedRoute } from '../../auth/ProtectedRoute';
import { AppShell } from './AppShell';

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

function setup(loggedIn = true) {
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
    if (String(input).endsWith('/auth/logout')) return new Response(null, { status: 204 });
    return loggedIn
      ? json(200, me)
      : json(401, { error: { code: 'unauthorized', message: 'Please log in to continue.', field: null } });
  });
  render(
    <MemoryRouter initialEntries={['/dashboard']}>
      <AuthProvider>
        <Routes>
          <Route
            element={
              <ProtectedRoute>
                <AppShell />
              </ProtectedRoute>
            }
          >
            <Route path="/dashboard" element={<p>Dashboard content</p>} />
            <Route path="/history" element={<p>History content</p>} />
          </Route>
          <Route path="/login" element={<p>Login page</p>} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );
}

afterEach(() => vi.restoreAllMocks());

describe('AppShell', () => {
  it('shows the six sidebar links', async () => {
    setup();
    const expected: [string, string][] = [
      ['Dashboard', '/dashboard'],
      ['Practice', '/practice'],
      ['Resume', '/resume'],
      ['History', '/history'],
      ['JD matcher', '/jd'],
      ['Settings', '/settings'],
    ];
    for (const [name, href] of expected) {
      expect(await screen.findByRole('link', { name })).toHaveAttribute('href', href);
    }
  });

  it('marks the current page and follows a click', async () => {
    setup();
    const dashboard = await screen.findByRole('link', { name: 'Dashboard' });
    const history = screen.getByRole('link', { name: 'History' });
    expect(dashboard).toHaveAttribute('aria-current', 'page');
    expect(history).not.toHaveAttribute('aria-current');

    await userEvent.click(history);
    expect(await screen.findByText('History content')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'History' })).toHaveAttribute('aria-current', 'page');
  });

  it('shows the initials, the name and the target role', async () => {
    setup();
    expect(await screen.findByText('MT')).toBeInTheDocument();
    expect(screen.getByText('Mahi Tank')).toBeInTheDocument();
    expect(screen.getByText('Backend developer')).toBeInTheDocument();
  });

  it('logs out from the account menu and goes to the login page', async () => {
    setup();
    await userEvent.click(await screen.findByRole('button', { name: /account menu/i }));
    await userEvent.click(screen.getByRole('button', { name: /log out/i }));
    expect(await screen.findByText('Login page')).toBeInTheDocument();
  });

  it('sends a logged-out visitor to the login page', async () => {
    setup(false);
    expect(await screen.findByText('Login page')).toBeInTheDocument();
  });
});
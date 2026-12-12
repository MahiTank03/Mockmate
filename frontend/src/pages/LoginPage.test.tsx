import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';
import LoginPage from './LoginPage';

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const notLoggedIn = json(401, { error: { code: 'unauthenticated', message: 'Log in to continue.', field: null } });

function setup(handler: (url: string) => Response) {
  const spy = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => handler(String(input)));
  render(
    <MemoryRouter initialEntries={['/login']}>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/dashboard" element={<p>Dashboard page</p>} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );
  return spy;
}

async function fillAndSubmit(email: string, password: string) {
  await userEvent.type(screen.getByLabelText('Email address'), email);
  await userEvent.type(screen.getByLabelText('Password'), password);
  await userEvent.click(screen.getByRole('button', { name: /log in/i }));
}

afterEach(() => vi.restoreAllMocks());

describe('LoginPage', () => {
  it('does not call the server when the form is empty', async () => {
    const spy = setup(() => notLoggedIn.clone());
    await userEvent.click(screen.getByRole('button', { name: /log in/i }));
    expect(screen.getByText('Enter your email address.')).toBeInTheDocument();
    expect(screen.getByText('Enter your password.')).toBeInTheDocument();
    expect(spy.mock.calls.filter(([url]) => String(url).includes('/auth/login'))).toHaveLength(0);
  });

  it('shows one friendly message when the password is wrong', async () => {
    setup((url) =>
      url.includes('/auth/login')
        ? json(401, { error: { code: 'invalid_credentials', message: 'Email or password is incorrect.', field: null } })
        : notLoggedIn.clone(),
    );
    await fillAndSubmit('aarav@example.com', 'wrong password here');
    expect(await screen.findByText('Email or password is incorrect.')).toBeInTheDocument();
  });

  it('goes to the dashboard after a successful login', async () => {
    const me = { id: '1', email: 'aarav@example.com', displayName: null, role: 'student', targetRole: null, difficulty: 'intermediate', onboardingStep: 1 };
    setup((url) => (url.includes('/auth/login') ? json(200, me) : notLoggedIn.clone()));
    await fillAndSubmit('aarav@example.com', 'blue tiffin at 7am');
    expect(await screen.findByText('Dashboard page')).toBeInTheDocument();
  });
});
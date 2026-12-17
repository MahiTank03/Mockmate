import { render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';
import LandingPage from './LandingPage';

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

function setup(response: Response) {
  vi.spyOn(globalThis, 'fetch').mockImplementation(async () => response.clone());
  render(
    <MemoryRouter>
      <AuthProvider>
        <LandingPage />
      </AuthProvider>
    </MemoryRouter>,
  );
}

const notLoggedIn = json(401, { error: { code: 'unauthorized', message: 'Please log in to continue.', field: null } });

const me = {
  id: '1',
  email: 'aarav@example.com',
  displayName: 'Aarav',
  role: 'student',
  targetRole: 'Backend developer',
  experienceLevel: 'student',
  difficulty: 'intermediate',
  onboardingStep: 4,
  aiConsentGiven: true,
  researchConsent: false,
};

afterEach(() => vi.restoreAllMocks());

describe('LandingPage', () => {
  it('shows the headline and sends every sign-up button to /signup', async () => {
    setup(notLoggedIn);
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent(/defend every line/i);
    const buttons = await screen.findAllByRole('link', { name: /start practising/i });
    expect(buttons.length).toBeGreaterThanOrEqual(3);
    buttons.forEach((b) => expect(b).toHaveAttribute('href', '/signup'));
    expect(screen.getByRole('link', { name: 'Log in' })).toHaveAttribute('href', '/login');
  });

  it('does not show a Pricing link, which is hidden for the MVP', async () => {
    setup(notLoggedIn);
    await screen.findByRole('link', { name: 'Log in' });
    expect(screen.queryByText(/pricing/i)).not.toBeInTheDocument();
  });

  it('shows a dashboard link instead of log in for a logged-in visitor', async () => {
    setup(json(200, me));
    expect(await screen.findByRole('link', { name: /go to dashboard/i })).toHaveAttribute('href', '/dashboard');
    expect(screen.queryByRole('link', { name: 'Log in' })).not.toBeInTheDocument();
  });

  it('has a footer whose links point at real sections', async () => {
    setup(notLoggedIn);
    await screen.findByRole('link', { name: 'Log in' });
    const footer = screen.getByRole('contentinfo');
    expect(within(footer).getByRole('link', { name: 'How it works' })).toHaveAttribute('href', '/#how-it-works');
    expect(within(footer).getByRole('link', { name: 'Rounds' })).toHaveAttribute('href', '/#rounds');
    expect(within(footer).getByRole('link', { name: 'Privacy notice' })).toHaveAttribute('href', '/privacy');
    expect(within(footer).getByRole('link', { name: /back to top/i })).toHaveAttribute('href', '#home');
    expect(within(footer).getByRole('link', { name: 'Start practising' })).toHaveAttribute('href', '/signup');
    expect(within(footer).queryByText(/pricing/i)).not.toBeInTheDocument();
  });

  it('shows the current year and the AI notice in the footer', async () => {
    setup(notLoggedIn);
    await screen.findByRole('link', { name: 'Log in' });
    const footer = screen.getByRole('contentinfo');
    expect(within(footer).getByText(new RegExp(String(new Date().getFullYear())))).toBeInTheDocument();
    expect(within(footer).getByText(/may be imperfect/i)).toBeInTheDocument();
  });
});
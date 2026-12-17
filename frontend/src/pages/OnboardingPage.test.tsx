import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';
import { ProtectedRoute } from '../auth/ProtectedRoute';
import OnboardingPage from './OnboardingPage';

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const baseMe = {
  id: '1',
  email: 'aarav@example.com',
  displayName: null,
  role: 'student',
  targetRole: null,
  experienceLevel: null,
  difficulty: 'intermediate',
  onboardingStep: 1,
  aiConsentGiven: false,
  researchConsent: false,
};

type Handler = (url: string, init?: RequestInit) => Response;

function setup(handler: Handler) {
  const spy = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const url = String(input);
    // The resume step asks whether a resume exists. These tests start with none.
    if (url.endsWith('/resumes/current')) {
      return json(404, { error: { code: 'not_found', message: "We couldn't find that.", field: null } });
    }
    return handler(url, init);
  });
  render(
    <MemoryRouter initialEntries={['/onboarding']}>
      <AuthProvider>
        <Routes>
          <Route
            path="/onboarding"
            element={
              <ProtectedRoute allowIncompleteOnboarding>
                <OnboardingPage />
              </ProtectedRoute>
            }
          />
          <Route path="/dashboard" element={<p>Dashboard page</p>} />
          <Route path="/login" element={<p>Login page</p>} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );
  return spy;
}

/** Calls made to one endpoint, for example callsTo(spy, 'PUT', '/me'). */
function callsTo(spy: ReturnType<typeof setup>, method: string, suffix: string) {
  return spy.mock.calls.filter(
    ([url, init]) => String(url).endsWith(suffix) && (init?.method ?? 'GET') === method,
  );
}

function bodyOf(call: Parameters<typeof fetch>) {
  return JSON.parse(String(call[1]?.body)) as unknown;
}

afterEach(() => vi.restoreAllMocks());

describe('OnboardingPage', () => {
  it('does not save the profile when the target role is empty', async () => {
    const spy = setup(() => json(200, baseMe));
    await screen.findByRole('heading', { name: 'Tell us about you' });
    await userEvent.click(screen.getByRole('button', { name: /continue/i }));
    expect(screen.getByText('Enter your target role.')).toBeInTheDocument();
    expect(callsTo(spy, 'PUT', '/me')).toHaveLength(0);
  });

  it('saves the trimmed profile and moves to the consent step', async () => {
    const spy = setup((_url, init) =>
      init?.method === 'PUT'
        ? json(200, { ...baseMe, targetRole: 'Backend developer', experienceLevel: 'student', onboardingStep: 2 })
        : json(200, baseMe),
    );
    await screen.findByRole('heading', { name: 'Tell us about you' });
    await userEvent.type(screen.getByLabelText('Target role'), '  Backend developer ');
    await userEvent.click(screen.getByRole('button', { name: /continue/i }));

    expect(await screen.findByRole('heading', { name: 'Your data, your choice' })).toBeInTheDocument();
    const puts = callsTo(spy, 'PUT', '/me');
    expect(puts).toHaveLength(1);
    expect(bodyOf(puts[0])).toEqual({
      displayName: '',
      targetRole: 'Backend developer',
      experienceLevel: 'student',
      difficulty: 'intermediate',
    });
  });

  it('does not continue from the consent step until the box is ticked', async () => {
    const spy = setup(() => json(200, { ...baseMe, onboardingStep: 2 }));
    await screen.findByRole('heading', { name: 'Your data, your choice' });
    await userEvent.click(screen.getByRole('button', { name: /continue/i }));
    expect(screen.getByText('Tick this box to continue.')).toBeInTheDocument();
    expect(callsTo(spy, 'POST', '/me/consent')).toHaveLength(0);
  });

  it('sends the consent and moves to the resume step', async () => {
    const spy = setup((_url, init) =>
      init?.method === 'POST' && _url.endsWith('/me/consent')
        ? json(200, { ...baseMe, onboardingStep: 3, aiConsentGiven: true })
        : json(200, { ...baseMe, onboardingStep: 2 }),
    );
    await screen.findByRole('heading', { name: 'Your data, your choice' });
    await userEvent.click(screen.getByRole('checkbox', { name: /i understand and agree/i }));
    await userEvent.click(screen.getByRole('button', { name: /continue/i }));

    expect(await screen.findByRole('heading', { name: 'Upload your resume' })).toBeInTheDocument();
    const posts = callsTo(spy, 'POST', '/me/consent');
    expect(posts).toHaveLength(1);
    expect(bodyOf(posts[0])).toEqual({ aiProcessing: true, researchConsent: false });
  });

  it('goes to the dashboard after skipping the resume and finishing setup', async () => {
    setup((_url, init) =>
      init?.method === 'POST' && _url.endsWith('/me/onboarding/finish')
        ? json(200, { ...baseMe, onboardingStep: 4, aiConsentGiven: true })
        : json(200, { ...baseMe, onboardingStep: 3, aiConsentGiven: true }),
    );
    await screen.findByRole('heading', { name: 'Upload your resume' });
    const skip = await screen.findByRole('button', { name: /skip for now/i });
    await vi.waitFor(() => expect(skip).toBeEnabled());
    await userEvent.click(skip);
    expect(await screen.findByText('Dashboard page')).toBeInTheDocument();
  });

  it('opens at the step the user stopped at', async () => {
    setup(() => json(200, { ...baseMe, onboardingStep: 3, aiConsentGiven: true }));
    expect(await screen.findByRole('heading', { name: 'Upload your resume' })).toBeInTheDocument();
  });

  it('sends a user who already finished onboarding to the dashboard', async () => {
    setup(() => json(200, { ...baseMe, onboardingStep: 4, aiConsentGiven: true }));
    expect(await screen.findByText('Dashboard page')).toBeInTheDocument();
  });

  it('sends a logged-out visitor to the login page', async () => {
    setup(() => json(401, { error: { code: 'unauthorized', message: 'Please log in to continue.', field: null } }));
    expect(await screen.findByText('Login page')).toBeInTheDocument();
  });
});
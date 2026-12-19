import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import ResumePage from './ResumePage';

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const notFound = { error: { code: 'not_found', message: "We couldn't find that.", field: null } };

const emptyData = {
  education: { college: '', degree: '', graduationYear: null },
  skills: [],
  projects: [],
  experience: [],
  lowConfidence: [],
};

const filledData = {
  education: { college: 'Sample College', degree: 'B.Tech', graduationYear: 2027 },
  skills: ['Java'],
  projects: [],
  experience: [],
  lowConfidence: [],
};

type Route = (init?: RequestInit) => Response;

/** Answers each "METHOD /path" with a canned reply. Any call we did not plan for fails the test. */
function setup(routes: Record<string, Route>) {
  const spy = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const key = `${init?.method ?? 'GET'} ${String(input).replace('/api/v1', '')}`;
    const route = routes[key];
    if (!route) {
      return json(500, { error: { code: 'unplanned', message: `Unplanned call: ${key}`, field: null } });
    }
    return route(init);
  });
  render(<ResumePage />);
  return spy;
}

afterEach(() => vi.restoreAllMocks());

describe('ResumePage manual entry', () => {
  it('offers manual entry next to the upload when there is no resume', async () => {
    setup({ 'GET /resumes/current/review': () => json(404, notFound) });

    expect(await screen.findByText(/drop your pdf here/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Enter my details manually' })).toBeEnabled();
  });

  it('creates an empty resume and shows the form to fill in', async () => {
    const spy = setup({
      'GET /resumes/current/review': () => json(404, notFound),
      'POST /resumes/manual': () => json(201, { id: 'm1', parseStatus: 'parsed', confirmed: false, data: emptyData }),
    });
    await userEvent.click(await screen.findByRole('button', { name: 'Enter my details manually' }));

    expect(await screen.findByRole('heading', { name: 'Check your resume' })).toBeInTheDocument();
    expect(screen.getByLabelText('College')).toHaveValue('');
    expect(screen.getByRole('button', { name: /confirm resume/i })).toBeDisabled();
    expect(screen.getByText('Enter your college.')).toBeInTheDocument();
    expect(screen.queryByText(/couldn.t read your resume automatically/i)).not.toBeInTheDocument();
    expect(spy.mock.calls.filter(([url]) => String(url).endsWith('/resumes/manual'))).toHaveLength(1);
  });

  it('shows the server message and keeps the upload when it fails', async () => {
    setup({
      'GET /resumes/current/review': () => json(404, notFound),
      'POST /resumes/manual': () =>
        json(409, { error: { code: 'consent_required', message: 'Please accept the privacy and AI notice before adding a resume.', field: null } }),
    });
    await userEvent.click(await screen.findByRole('button', { name: 'Enter my details manually' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Please accept the privacy and AI notice');
    expect(screen.getByText(/drop your pdf here/i)).toBeInTheDocument();
  });

  it('is not offered once a resume exists, so a good one is never replaced by accident', async () => {
    setup({
      'GET /resumes/current/review': () => json(200, { id: 'r1', parseStatus: 'parsed', confirmed: false, data: filledData }),
    });

    expect(await screen.findByDisplayValue('Sample College')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Enter my details manually' })).not.toBeInTheDocument();
  });
});
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import ResumePage from './ResumePage';

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const notFound = { error: { code: 'not_found', message: "We couldn't find that.", field: null } };

const data = {
  education: { college: 'Sample Engineering College', degree: 'B.Tech, Computer Engineering', graduationYear: 2027 },
  skills: ['Java', 'MySQL'],
  projects: [{ name: 'Online Shopping', description: 'Store with orders.', technologies: ['Java', 'MySQL'] }],
  experience: ['Summer intern'],
  lowConfidence: ['projects'],
};

const emptyData = {
  education: { college: '', degree: '', graduationYear: null },
  skills: [],
  projects: [],
  experience: [],
  lowConfidence: [],
};

function review(over: Record<string, unknown> = {}) {
  return { id: 'r1', parseStatus: 'parsed', confirmed: false, data, ...over };
}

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

function callsTo(spy: ReturnType<typeof setup>, method: string, suffix: string) {
  return spy.mock.calls.filter(([url, init]) => String(url).endsWith(suffix) && (init?.method ?? 'GET') === method);
}

afterEach(() => vi.restoreAllMocks());

describe('ResumePage', () => {
  it('offers an upload when there is no resume yet', async () => {
    setup({ 'GET /resumes/current/review': () => json(404, notFound) });
    expect(await screen.findByText(/drop your pdf here/i)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /confirm resume/i })).not.toBeInTheDocument();
  });

  it('reads a new upload with the AI and fills the form', async () => {
    const spy = setup({
      'GET /resumes/current/review': () => json(200, review({ parseStatus: 'pending', data: emptyData })),
      'POST /resumes/r1/parse': () => json(200, review()),
    });
    expect(await screen.findByDisplayValue('Sample Engineering College')).toBeInTheDocument();
    expect(callsTo(spy, 'POST', '/resumes/r1/parse')).toHaveLength(1);
    expect(screen.getByDisplayValue('Online Shopping')).toBeInTheDocument();
    expect(screen.getByDisplayValue('Java, MySQL')).toBeInTheDocument();
  });

  it('shows a resume that was already read without asking the AI again', async () => {
    const spy = setup({ 'GET /resumes/current/review': () => json(200, review()) });
    expect(await screen.findByDisplayValue('Sample Engineering College')).toBeInTheDocument();
    expect(callsTo(spy, 'POST', '/resumes/r1/parse')).toHaveLength(0);
    expect(screen.getByRole('button', { name: 'Remove Java' })).toBeInTheDocument();
    expect(screen.getAllByText('Please check')).toHaveLength(1); // only the projects section is flagged
  });

  it('shows an empty form with a notice when the AI could not read the resume', async () => {
    setup({ 'GET /resumes/current/review': () => json(200, review({ parseStatus: 'failed', data: emptyData })) });
    expect(await screen.findByText(/couldn.t read your resume automatically/i)).toBeInTheDocument();
    expect(screen.getByLabelText('College')).toHaveValue('');
    expect(screen.getByRole('button', { name: /confirm resume/i })).toBeDisabled();
    expect(screen.getByText('Enter your college.')).toBeInTheDocument();
  });

  it('turns Confirm on once college, degree and a skill are filled in', async () => {
    setup({ 'GET /resumes/current/review': () => json(200, review({ parseStatus: 'failed', data: emptyData })) });
    await screen.findByLabelText('College');

    await userEvent.type(screen.getByLabelText('College'), 'Sample College');
    expect(screen.getByRole('button', { name: /confirm resume/i })).toBeDisabled();
    await userEvent.type(screen.getByLabelText('Degree'), 'B.Tech');
    expect(screen.getByText('Add at least one skill.')).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText('Add a skill'), 'Java{Enter}');

    expect(screen.getByRole('button', { name: 'Remove Java' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /confirm resume/i })).toBeEnabled();
  });

  it('sends the corrected resume to the server and then shows Confirmed', async () => {
    let sent: unknown = null;
    setup({
      'GET /resumes/current/review': () => json(200, review()),
      'PUT /resumes/r1': (init) => {
        sent = JSON.parse(String(init?.body));
        return json(200, review({ confirmed: true, data: { ...data, lowConfidence: [] } }));
      },
    });
    await userEvent.click(await screen.findByRole('button', { name: /confirm resume/i }));

    expect(await screen.findByText('Resume confirmed.')).toBeInTheDocument();
    expect(sent).toEqual({
      education: { college: 'Sample Engineering College', degree: 'B.Tech, Computer Engineering', graduationYear: 2027 },
      skills: ['Java', 'MySQL'],
      projects: [{ name: 'Online Shopping', description: 'Store with orders.', technologies: ['Java', 'MySQL'] }],
      experience: ['Summer intern'],
      lowConfidence: [],
    });
    expect(screen.getByRole('button', { name: /^confirmed$/i })).toBeDisabled();
    expect(screen.queryByText('Please check')).not.toBeInTheDocument();
  });

  it('lets a confirmed resume be confirmed again after an edit', async () => {
    setup({ 'GET /resumes/current/review': () => json(200, review({ confirmed: true, data: { ...data, lowConfidence: [] } })) });
    expect(await screen.findByRole('button', { name: /^confirmed$/i })).toBeDisabled();

    await userEvent.type(screen.getByLabelText('Degree'), '!');
    expect(screen.getByRole('button', { name: /confirm resume/i })).toBeEnabled();
  });

  it('shows the server message when confirming fails', async () => {
    setup({
      'GET /resumes/current/review': () => json(200, review()),
      'PUT /resumes/r1': () => json(400, { error: { code: 'validation_error', message: 'Add at least one skill.', field: 'skills' } }),
    });
    await userEvent.click(await screen.findByRole('button', { name: /confirm resume/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Add at least one skill.');
  });

  it('offers Try again when the server cannot be reached', async () => {
    vi.spyOn(globalThis, 'fetch')
      .mockRejectedValueOnce(new TypeError('offline'))
      .mockImplementation(async () => json(404, notFound));
    render(<ResumePage />);

    expect(await screen.findByRole('alert')).toHaveTextContent(/can.t reach mockmate/i);
    await userEvent.click(screen.getByRole('button', { name: /try again/i }));
    expect(await screen.findByText(/drop your pdf here/i)).toBeInTheDocument();
  });
});
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import InterviewPage from './InterviewPage';

const base = {
  id: 's1',
  round: 'project',
  difficulty: 'beginner',
  state: 'AWAITING_ANSWER',
  status: 'active',
  questionNumber: 1,
  questionCount: 8,
  claims: [],
};

const first = {
  id: 't1',
  seq: 1,
  question: 'First question?',
  answer: null,
  followUp: false,
  evalStatus: 'pending',
  feedback: null,
};

const feedback = {
  correctness: 6,
  depth: 3,
  clarity: 7,
  reason: 'Clear but short.',
  wentWell: [],
  improve: [],
  betterOutline: '',
};

const json = (body: unknown) =>
  new Response(JSON.stringify(body), { status: 200, headers: { 'Content-Type': 'application/json' } });

function setup(start: unknown, afterAnswer?: unknown) {
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) =>
    json(String(input).endsWith('/answers') ? afterAnswer : start),
  );
  render(
    <MemoryRouter initialEntries={['/session/s1']}>
      <Routes>
        <Route path="/session/:id" element={<InterviewPage />} />
      </Routes>
    </MemoryRouter>,
  );
}

afterEach(() => {
  vi.restoreAllMocks();
  localStorage.clear();
});

describe('InterviewPage', () => {
  it('shows feedback first and the next question after Continue', async () => {
    setup(
      { ...base, turns: [first] },
      {
        ...base,
        turns: [
          { ...first, answer: 'My answer', evalStatus: 'scored', feedback },
          { ...first, id: 't2', seq: 2, question: 'Second question?' },
        ],
      },
    );
    await userEvent.type(await screen.findByRole('textbox', { name: 'Your answer' }), 'My answer');
    await userEvent.click(screen.getByRole('button', { name: /submit answer/i }));

    expect(await screen.findByText('Feedback on this answer')).toBeInTheDocument();
    expect(screen.queryByText('Second question?')).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: /continue/i }));
    expect(screen.getByText('Second question?')).toBeInTheDocument();
  });

  it('offers try again and skip when the review failed', async () => {
    setup({ ...base, turns: [{ ...first, answer: 'My answer', evalStatus: 'failed' }] });
    expect(await screen.findByRole('button', { name: 'Try again' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Skip question' })).toBeInTheDocument();
  });
});
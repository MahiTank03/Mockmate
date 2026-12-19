import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/api/client';
import { createSession, fetchToday } from '../../lib/api/sessions';
import { PracticeButton } from './PracticeButton';

vi.mock('../../lib/api/sessions', () => ({ fetchToday: vi.fn(), createSession: vi.fn() }));

function setup(focus?: string[]) {
  render(
    <MemoryRouter initialEntries={['/report']}>
      <Routes>
        <Route
          path="/report"
          element={
            <PracticeButton round="technical" focus={focus}>
              Practise this
            </PracticeButton>
          }
        />
        <Route path="/session/:id" element={<p>Interview page</p>} />
        <Route path="/resume" element={<p>Resume page</p>} />
      </Routes>
    </MemoryRouter>,
  );
  return screen.getByRole('button', { name: 'Practise this' });
}

beforeEach(() => {
  vi.mocked(fetchToday).mockReset();
  vi.mocked(fetchToday).mockResolvedValue({ used: 0, limit: 3, resumeReady: true, difficulty: 'beginner' });
  vi.mocked(createSession).mockReset();
});

describe('PracticeButton', () => {
  it('starts a session with the profile difficulty and the focus, then opens it', async () => {
    vi.mocked(createSession).mockResolvedValue({ id: 'abc', remaining: 2 });
    await userEvent.click(setup(['Kafka', 'Docker']));

    expect(await screen.findByText('Interview page')).toBeInTheDocument();
    expect(createSession).toHaveBeenCalledWith('technical', 'beginner', ['Kafka', 'Docker']);
  });

  it('sends no focus for a plain round', async () => {
    vi.mocked(createSession).mockResolvedValue({ id: 'abc', remaining: 2 });
    await userEvent.click(setup());

    expect(await screen.findByText('Interview page')).toBeInTheDocument();
    expect(createSession).toHaveBeenCalledWith('technical', 'beginner', undefined);
  });

  it('creates only one session when it is clicked twice', async () => {
    vi.mocked(createSession).mockReturnValue(new Promise(() => {}));
    const button = setup(['Kafka']);
    await userEvent.click(button);
    await userEvent.click(button);

    await waitFor(() => expect(createSession).toHaveBeenCalledTimes(1));
    expect(button).toBeDisabled();
  });

  it('shows the daily limit message and stays on the page', async () => {
    vi.mocked(createSession).mockRejectedValue(
      new ApiError(429, 'daily_limit', "You've used today's 3 sessions. Come back tomorrow."),
    );
    const button = setup(['Kafka']);
    await userEvent.click(button);

    expect(await screen.findByRole('alert')).toHaveTextContent("You've used today's 3 sessions. Come back tomorrow.");
    expect(screen.queryByText('Interview page')).not.toBeInTheDocument();
    expect(button).toBeEnabled();
  });

  it('links to the resume when it is not confirmed', async () => {
    vi.mocked(createSession).mockRejectedValue(new ApiError(409, 'resume_not_confirmed', 'Confirm your resume first.'));
    await userEvent.click(setup(['Kafka']));

    expect(await screen.findByRole('alert')).toHaveTextContent('Confirm your resume first.');
    expect(screen.getByRole('link', { name: 'Go to your resume' })).toHaveAttribute('href', '/resume');
  });

  it('shows a friendly message for an unexpected error', async () => {
    vi.mocked(createSession).mockRejectedValue(new Error('boom'));
    await userEvent.click(setup());

    expect(await screen.findByRole('alert')).toHaveTextContent('Something went wrong. Try again.');
  });
});
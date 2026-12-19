import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../lib/api/client';
import { matchJd } from '../lib/api/jd';
import JdPage from './JdPage';

vi.mock('../lib/api/jd', async () => {
  const actual = await vi.importActual<typeof import('../lib/api/jd')>('../lib/api/jd');
  return { ...actual, matchJd: vi.fn() };
});

const TEXT = 'We are hiring a backend developer. You will build REST APIs with Java and Kafka and deploy with Docker.';

function setup() {
  render(
    <MemoryRouter>
      <JdPage />
    </MemoryRouter>,
  );
  return screen.getByLabelText('Job description');
}

describe('JdPage', () => {
  beforeEach(() => {
    vi.mocked(matchJd).mockReset();
  });

  it('keeps the button off until enough text is pasted', () => {
    const box = setup();
    const button = screen.getByRole('button', { name: 'Match skills' });
    expect(button).toBeDisabled();

    fireEvent.change(box, { target: { value: TEXT } });
    expect(button).toBeEnabled();
  });

  it('shows the status and the reason for each skill', async () => {
    vi.mocked(matchJd).mockResolvedValue({
      resumeSkills: ['Java'],
      jobSkills: ['Java', 'Kafka'],
      rows: [
        { skill: 'Java', status: 'strong', why: 'Supported in Project deep-dive' },
        { skill: 'Kafka', status: 'missing', why: 'Not on your resume' },
      ],
      strong: 1,
      needsPractice: 0,
      missing: 1,
    });
    const box = setup();
    fireEvent.change(box, { target: { value: TEXT } });
    fireEvent.click(screen.getByRole('button', { name: 'Match skills' }));

    expect(await screen.findByText('Kafka')).toBeInTheDocument();
    expect(screen.getByText('Supported in Project deep-dive')).toBeInTheDocument();
    expect(screen.getByText('Not on your resume')).toBeInTheDocument();
    expect(screen.getByText('Strong match')).toBeInTheDocument();
    expect(screen.getByText('Missing', { selector: 'span' })).toBeInTheDocument();
    expect(matchJd).toHaveBeenCalledWith(TEXT);
  });

  it('shows the server message, and a link when the resume is not confirmed', async () => {
    vi.mocked(matchJd).mockRejectedValue(new ApiError(409, 'resume_not_confirmed', 'Confirm your resume first.'));
    const box = setup();
    fireEvent.change(box, { target: { value: TEXT } });
    fireEvent.click(screen.getByRole('button', { name: 'Match skills' }));

    await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Confirm your resume first.'));
    expect(screen.getByRole('link', { name: 'Go to your resume' })).toHaveAttribute('href', '/resume');
  });
});
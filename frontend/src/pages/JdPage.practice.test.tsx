import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { matchJd } from '../lib/api/jd';
import type { JdResult, JdRow } from '../lib/api/jd';
import { createSession, fetchToday } from '../lib/api/sessions';
import JdPage from './JdPage';

vi.mock('../lib/api/jd', async () => {
  const actual = await vi.importActual<typeof import('../lib/api/jd')>('../lib/api/jd');
  return { ...actual, matchJd: vi.fn() };
});
vi.mock('../lib/api/sessions', () => ({ fetchToday: vi.fn(), createSession: vi.fn() }));

const TEXT = 'We are hiring a backend developer. You will build REST APIs with Java and Kafka and deploy with Docker.';

const row = (skill: string, status: JdRow['status']): JdRow => ({ skill, status, why: 'because' });

function result(rows: JdRow[]): JdResult {
  return {
    resumeSkills: ['Java'],
    jobSkills: rows.map((r) => r.skill),
    rows,
    strong: rows.filter((r) => r.status === 'strong').length,
    needsPractice: rows.filter((r) => r.status === 'needs_practice').length,
    missing: rows.filter((r) => r.status === 'missing').length,
  };
}

async function match(rows: JdRow[]) {
  vi.mocked(matchJd).mockResolvedValue(result(rows));
  render(
    <MemoryRouter initialEntries={['/jd']}>
      <Routes>
        <Route path="/jd" element={<JdPage />} />
        <Route path="/session/:id" element={<p>Interview page</p>} />
      </Routes>
    </MemoryRouter>,
  );
  fireEvent.change(screen.getByLabelText('Job description'), { target: { value: TEXT } });
  fireEvent.click(screen.getByRole('button', { name: 'Match skills' }));
}

beforeEach(() => {
  vi.mocked(matchJd).mockReset();
  vi.mocked(fetchToday).mockReset();
  vi.mocked(fetchToday).mockResolvedValue({ used: 0, limit: 3, resumeReady: true, difficulty: 'intermediate' });
  vi.mocked(createSession).mockReset();
  vi.mocked(createSession).mockResolvedValue({ id: 'abc', remaining: 2 });
});

describe('JdPage practice button', () => {
  it('starts a Technical round that asks the gaps first, practice before missing', async () => {
    await match([row('Java', 'strong'), row('Kafka', 'missing'), row('Docker', 'needs_practice')]);

    const button = await screen.findByRole('button', { name: 'Practise these skills' });
    expect(screen.getByText('Starts a Technical round that asks about Docker, Kafka first.')).toBeInTheDocument();
    await userEvent.click(button);

    expect(await screen.findByText('Interview page')).toBeInTheDocument();
    expect(createSession).toHaveBeenCalledWith('technical', 'intermediate', ['Docker', 'Kafka']);
  });

  it('uses only the first 5 gaps and says so', async () => {
    await match(['S1', 'S2', 'S3', 'S4', 'S5', 'S6', 'S7'].map((s) => row(s, 'missing')));

    await userEvent.click(await screen.findByRole('button', { name: 'Practise these skills' }));
    expect(screen.queryByText(/the first 5 of 7 gaps/)).toBeNull(); // we left the page
    expect(createSession).toHaveBeenCalledWith('technical', 'intermediate', ['S1', 'S2', 'S3', 'S4', 'S5']);
  });

  it('has no practice button when every skill is a strong match', async () => {
    await match([row('Java', 'strong')]);

    expect(await screen.findByText('Your match')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Practise these skills' })).not.toBeInTheDocument();
  });
});
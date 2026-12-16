import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { fetchHistory } from '../lib/api/history';
import HistoryPage from './HistoryPage';

vi.mock('../lib/api/history', () => ({ fetchHistory: vi.fn(), fetchActive: vi.fn() }));

function renderPage() {
  return render(
    <MemoryRouter>
      <HistoryPage />
    </MemoryRouter>,
  );
}

describe('HistoryPage', () => {
  it('shows each session with its score, claims and a report link', async () => {
    vi.mocked(fetchHistory).mockResolvedValue({
      total: 1,
      page: 1,
      pageSize: 10,
      sessions: [
        {
          id: 'abc',
          round: 'project',
          difficulty: 'intermediate',
          status: 'completed',
          startedAt: '2026-12-09T10:00:00Z',
          endedAt: '2026-12-09T10:20:00Z',
          overall: 6.9,
          answered: 9,
          claimsDefended: 3,
          claimsTested: 5,
        },
      ],
    });
    renderPage();
    const link = await screen.findByRole('link', { name: 'Open report' });
    expect(link.getAttribute('href')).toBe('/session/abc/report');
    expect(screen.getByText('6.9')).toBeTruthy();
    expect(screen.getByText('3 / 5')).toBeTruthy();
    expect(screen.getByText('1 session · newest first')).toBeTruthy();
  });

  it('shows a friendly message when there are no sessions', async () => {
    vi.mocked(fetchHistory).mockResolvedValue({ total: 0, page: 1, pageSize: 10, sessions: [] });
    renderPage();
    expect(await screen.findByText('No sessions yet')).toBeTruthy();
  });
});
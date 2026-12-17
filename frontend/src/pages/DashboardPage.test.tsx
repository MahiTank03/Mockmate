import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { fetchDashboard } from '../lib/api/dashboard';
import type { Dashboard } from '../lib/api/dashboard';
import DashboardPage from './DashboardPage';

vi.mock('../auth/AuthContext', () => ({ useAuth: () => ({ user: null }) }));
vi.mock('../lib/api/dashboard', () => ({ fetchDashboard: vi.fn() }));

const empty: Dashboard = {
  sessionsCompleted: 0,
  sessionsThisWeek: 0,
  averageScore: null,
  averageNote: null,
  claimsDefended: 0,
  claimsTested: 0,
  lastSessionAt: null,
  trend: [],
  topics: [],
  readiness: { label: 'Early data', headline: 'Building up', text: 'Finish your first interview to start.', sessions: 0 },
  nextSteps: [],
  retryImprovement: null,
  retriedQuestions: 0,
};

const oneSession: Dashboard = {
  ...empty,
  sessionsCompleted: 1,
  sessionsThisWeek: 1,
  averageScore: 1.2,
  averageNote: 'From your first session',
  trend: [{ label: 'S1', date: '2026-12-15T11:35:48Z', overall: 1.2 }],
  topics: [{ name: 'Project', answers: 2, average: 1.2 }],
  readiness: {
    label: 'Early data',
    headline: 'Building up',
    text: 'Based on 1 session. Complete 2 more to see a trend instead of a guess.',
    sessions: 1,
  },
  nextSteps: [{ title: 'Revisit Project', text: 'Your average here is 1.2 out of 10.' }],
};

function renderPage() {
  return render(
    <MemoryRouter>
      <DashboardPage />
    </MemoryRouter>,
  );
}

describe('DashboardPage', () => {
  it('shows the empty state before the first session', async () => {
    vi.mocked(fetchDashboard).mockResolvedValue(empty);
    renderPage();
    expect(await screen.findByText('Not enough data yet')).toBeInTheDocument();
  });

  it('shows early data instead of a precise verdict after one session', async () => {
    vi.mocked(fetchDashboard).mockResolvedValue(oneSession);
    renderPage();
    expect(await screen.findByText('Building up')).toBeInTheDocument();
    expect(screen.getByText('From your first session')).toBeInTheDocument();
    expect(screen.getByText('Not enough data yet. Finish 2 sessions to see your trend.')).toBeInTheDocument();
    expect(screen.getByText('Revisit Project')).toBeInTheDocument();
    expect(screen.getByText('Retry a question to see your gain here.')).toBeInTheDocument();
  });

  it('shows the average retry gain once questions were retried', async () => {
    vi.mocked(fetchDashboard).mockResolvedValue({ ...oneSession, retryImprovement: 1.8, retriedQuestions: 2 });
    renderPage();
    expect(await screen.findByText('+1.8')).toBeInTheDocument();
    expect(screen.getByText('Average change over 2 retried questions')).toBeInTheDocument();
  });
});
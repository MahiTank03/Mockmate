import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import PrivacyPage from './PrivacyPage';

vi.mock('../components/landing/LandingFooter', () => ({ LandingFooter: () => null }));

describe('PrivacyPage', () => {
  it('covers AI, voice, retention, deletion and research', () => {
    render(
      <MemoryRouter>
        <PrivacyPage />
      </MemoryRouter>,
    );
    for (const name of ['How AI uses it', 'Voice', 'How long we keep it', 'How to delete it', 'Research (optional)']) {
      expect(screen.getByRole('heading', { name })).toBeInTheDocument();
    }
  });
});
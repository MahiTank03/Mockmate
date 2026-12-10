import { render, screen } from '@testing-library/react';
import { ClaimBadge } from './ClaimBadge';
import { ScoreMeter, scoreBand } from './ScoreMeter';

describe('ClaimBadge', () => {
  it.each([
    ['untested', 'Untested'],
    ['supported', 'Supported'],
    ['vague', 'Needs more detail'],
    ['contradicted', 'Inconsistent'],
  ] as const)('%s shows a text label', (status, label) => {
    render(<ClaimBadge status={status} />);
    expect(screen.getByText(label)).toBeInTheDocument();
  });
});

describe('ScoreMeter', () => {
  it('exposes an accessible meter with a text band', () => {
    render(<ScoreMeter label="Depth" value={4} />);
    const meter = screen.getByRole('meter', { name: 'Depth' });
    expect(meter).toHaveAttribute('aria-valuetext', '4 out of 10, Developing');
  });

  it('matches the bands used in the mockups', () => {
    expect(scoreBand(4)).toBe('Developing');
    expect(scoreBand(7)).toBe('Solid');
    expect(scoreBand(8)).toBe('Strong');
  });
});

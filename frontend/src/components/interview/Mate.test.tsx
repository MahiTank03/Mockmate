import { render, screen } from '@testing-library/react';
import { Mate } from './Mate';

describe('Mate', () => {
  it.each(['idle', 'listening', 'thinking', 'happy', 'neutral', 'concerned'] as const)('draws the %s mood', (mood) => {
    render(<Mate mood={mood} speaking={mood === 'idle'} />);
    expect(screen.getByRole('img', { name: /your interviewer/i })).toBeInTheDocument();
  });
});

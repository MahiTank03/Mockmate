import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { describe, expect, it } from 'vitest';
import { emptyDraft } from '../../lib/resumeForm';
import type { Draft } from '../../lib/resumeForm';
import { ReviewForm } from './ReviewForm';

function Harness({ initial = emptyDraft() }: { initial?: Draft }) {
  const [draft, setDraft] = useState(initial);
  return <ReviewForm draft={draft} onChange={setDraft} flags={[]} />;
}

const box = () => screen.getByLabelText('Add a skill');

describe('skill suggestions', () => {
  it('shows skills that start with what is typed', async () => {
    render(<Harness />);
    await userEvent.type(box(), 'ja');

    const names = within(screen.getByRole('listbox')).getAllByRole('option').map((o) => o.textContent);
    expect(names.slice(0, 2)).toEqual(['Java', 'JavaScript']);
  });

  it('adds a clicked suggestion and clears the box', async () => {
    render(<Harness />);
    await userEvent.type(box(), 'ja');
    await userEvent.click(screen.getByRole('option', { name: 'JavaScript' }));

    expect(screen.getByRole('button', { name: 'Remove JavaScript' })).toBeInTheDocument();
    expect(box()).toHaveValue('');
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
  });

  it('chooses with the arrow keys and Enter', async () => {
    render(<Harness />);
    await userEvent.type(box(), 'ja{ArrowDown}{ArrowDown}{Enter}');

    expect(screen.getByRole('button', { name: 'Remove JavaScript' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Remove Java' })).not.toBeInTheDocument();
  });

  it('adds what was typed when Enter is pressed with nothing chosen', async () => {
    render(<Harness />);
    await userEvent.type(box(), 'Java{Enter}');

    expect(screen.getByRole('button', { name: 'Remove Java' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Remove JavaScript' })).not.toBeInTheDocument();
  });

  it('lets the student add a skill that is not in the list', async () => {
    render(<Harness />);
    await userEvent.type(box(), 'my own tool{Enter}');

    expect(screen.getByRole('button', { name: 'Remove my own tool' })).toBeInTheDocument();
  });

  it('does not suggest a skill that is already added', async () => {
    render(<Harness initial={{ ...emptyDraft(), skills: ['Java'] }} />);
    await userEvent.type(box(), 'ja');

    const names = within(screen.getByRole('listbox')).getAllByRole('option').map((o) => o.textContent);
    expect(names).not.toContain('Java');
    expect(names).toContain('JavaScript');
  });

  it('closes the list with Escape', async () => {
    render(<Harness />);
    await userEvent.type(box(), 'ja');
    expect(screen.getByRole('listbox')).toBeInTheDocument();

    await userEvent.keyboard('{Escape}');
    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
  });

  it('shows no list when nothing matches', async () => {
    render(<Harness />);
    await userEvent.type(box(), 'zzzqx');

    expect(screen.queryByRole('listbox')).not.toBeInTheDocument();
  });
});
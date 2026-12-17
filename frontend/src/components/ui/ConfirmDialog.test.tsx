import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/api/client';
import { ConfirmDialog } from './ConfirmDialog';

function setup(props: { requirePassword?: boolean; onConfirm?: (password: string) => Promise<void> } = {}) {
  const onClose = vi.fn();
  const onConfirm = props.onConfirm ?? vi.fn(async () => {});
  render(
    <ConfirmDialog
      title="Delete things?"
      confirmLabel="Yes, delete"
      requirePassword={props.requirePassword}
      onConfirm={onConfirm}
      onClose={onClose}
    >
      <p>This removes your things.</p>
    </ConfirmDialog>,
  );
  return { onClose, onConfirm };
}

describe('ConfirmDialog', () => {
  it('names what will be removed and starts on Cancel', () => {
    setup();
    expect(screen.getByRole('dialog', { name: 'Delete things?' })).toBeInTheDocument();
    expect(screen.getByText('This removes your things.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Cancel' })).toHaveFocus();
  });

  it('closes with Cancel, Escape or a click outside, without deleting', async () => {
    const { onClose, onConfirm } = setup();
    await userEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    await userEvent.keyboard('{Escape}');
    fireEvent.mouseDown(screen.getByRole('dialog').parentElement as HTMLElement);
    expect(onClose).toHaveBeenCalledTimes(3);
    expect(onConfirm).not.toHaveBeenCalled();
  });

  it('runs the action when confirmed', async () => {
    const { onConfirm } = setup();
    await userEvent.click(screen.getByRole('button', { name: 'Yes, delete' }));
    expect(onConfirm).toHaveBeenCalledTimes(1);
  });

  it('asks for the password first and sends it', async () => {
    const { onConfirm } = setup({ requirePassword: true });
    expect(screen.getByLabelText('Your password')).toHaveFocus();

    await userEvent.click(screen.getByRole('button', { name: 'Yes, delete' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Enter your password to continue.');
    expect(onConfirm).not.toHaveBeenCalled();

    await userEvent.type(screen.getByLabelText('Your password'), 'correct horse battery');
    await userEvent.click(screen.getByRole('button', { name: 'Yes, delete' }));
    expect(onConfirm).toHaveBeenCalledWith('correct horse battery');
  });

  it('shows the server message and lets the user try again', async () => {
    const onConfirm = vi.fn(async () => {
      throw new ApiError(400, 'wrong_password', 'That password is incorrect.', 'password');
    });
    setup({ requirePassword: true, onConfirm });

    await userEvent.type(screen.getByLabelText('Your password'), 'not it');
    await userEvent.click(screen.getByRole('button', { name: 'Yes, delete' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('That password is incorrect.');
    expect(screen.getByRole('button', { name: 'Yes, delete' })).toBeEnabled();
  });

  it('cannot be closed while the request is running', async () => {
    const onConfirm = vi.fn(() => new Promise<void>(() => {}));
    const { onClose } = setup({ onConfirm });

    await userEvent.click(screen.getByRole('button', { name: 'Yes, delete' }));
    await userEvent.keyboard('{Escape}');
    fireEvent.mouseDown(screen.getByRole('dialog').parentElement as HTMLElement);

    expect(onClose).not.toHaveBeenCalled();
    expect(screen.getByRole('button', { name: 'Cancel' })).toBeDisabled();
  });
});
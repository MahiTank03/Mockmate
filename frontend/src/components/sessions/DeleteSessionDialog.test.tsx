import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../lib/api/client';
import { deleteSession } from '../../lib/api/data';
import { DeleteSessionDialog } from './DeleteSessionDialog';

vi.mock('../../lib/api/data', () => ({ deleteSession: vi.fn() }));

function open() {
  const onDeleted = vi.fn();
  render(<DeleteSessionDialog id="abc" onDeleted={onDeleted} onClose={vi.fn()} />);
  fireEvent.click(screen.getByRole('button', { name: 'Yes, delete session' }));
  return onDeleted;
}

describe('DeleteSessionDialog', () => {
  beforeEach(() => {
    vi.mocked(deleteSession).mockReset();
  });

  it('deletes the session and tells the page', async () => {
    vi.mocked(deleteSession).mockResolvedValue(undefined);
    const onDeleted = open();
    await waitFor(() => expect(onDeleted).toHaveBeenCalled());
    expect(deleteSession).toHaveBeenCalledWith('abc');
  });

  it('treats an already deleted session as done', async () => {
    vi.mocked(deleteSession).mockRejectedValue(new ApiError(404, 'not_found', 'Not found'));
    const onDeleted = open();
    await waitFor(() => expect(onDeleted).toHaveBeenCalled());
  });

  it('shows the error and keeps the session when it fails', async () => {
    vi.mocked(deleteSession).mockRejectedValue(new ApiError(500, 'error', 'Could not delete.'));
    const onDeleted = open();
    expect(await screen.findByRole('alert')).toHaveTextContent('Could not delete.');
    expect(onDeleted).not.toHaveBeenCalled();
  });
});
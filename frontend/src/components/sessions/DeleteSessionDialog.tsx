import { ApiError } from '../../lib/api/client';
import { deleteSession } from '../../lib/api/data';
import { ConfirmDialog } from '../ui/ConfirmDialog';

interface Props {
  id: string;
  onDeleted: () => void;
  onClose: () => void;
}

export function DeleteSessionDialog({ id, onDeleted, onClose }: Props) {
  async function remove() {
    try {
      await deleteSession(id);
    } catch (err) {
      // 404 means it is already gone, which is what the user wanted.
      if (!(err instanceof ApiError && err.status === 404)) throw err;
    }
    onDeleted();
  }

  return (
    <ConfirmDialog title="Delete this session?" confirmLabel="Yes, delete session" onConfirm={remove} onClose={onClose}>
      <p>This removes:</p>
      <ul className="list-disc space-y-1 pl-5">
        <li>Its questions and your answers</li>
        <li>Its scores, retries and feedback</li>
        <li>Its report</li>
      </ul>
      <p>Your resume and other sessions stay. This cannot be undone.</p>
    </ConfirmDialog>
  );
}
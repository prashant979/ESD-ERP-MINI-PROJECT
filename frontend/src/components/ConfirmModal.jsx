import { useEffect, useState } from 'react';

/** Confirmation dialog for selecting students, with an optional comment. */
export default function ConfirmModal({ open, title, students, busy, onConfirm, onCancel }) {
  const [comments, setComments] = useState('');

  useEffect(() => {
    if (open) setComments('');
  }, [open]);

  useEffect(() => {
    if (!open) return undefined;
    const onKey = (e) => e.key === 'Escape' && !busy && onCancel();
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [open, busy, onCancel]);

  if (!open) return null;

  return (
    <div className="modal-backdrop" onMouseDown={() => !busy && onCancel()}>
      <div
        className="modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="confirm-title"
        onMouseDown={(e) => e.stopPropagation()}
      >
        <h2 id="confirm-title">{title}</h2>
        <ul className="modal-list">
          {students.map((s) => (
            <li key={s.studentId}>
              <span className="mono">{s.rollNumber}</span> {s.fullName}
              {!s.applied && <span className="badge badge-warn">Did not apply</span>}
            </li>
          ))}
        </ul>
        <label className="field">
          <span>Comments (optional)</span>
          <textarea
            rows={3}
            maxLength={500}
            value={comments}
            onChange={(e) => setComments(e.target.value)}
            placeholder="e.g. Cleared all interview rounds"
          />
        </label>
        <div className="modal-actions">
          <button type="button" className="btn btn-ghost" onClick={onCancel} disabled={busy}>
            Cancel
          </button>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => onConfirm(comments.trim())}
            disabled={busy}
          >
            {busy ? 'Selecting…' : `Confirm selection`}
          </button>
        </div>
      </div>
    </div>
  );
}

import { formatDate, formatGrade } from '../utils/format.js';

/** Can this row be ticked / selected right now? Returns a reason string if not. */
export function blockReason(row, seatsLeft) {
  if (row.status === 'SELECTED') return 'Already selected';
  if (!row.eligible) return 'Not eligible for this offer';
  if (row.selectedElsewhere) return `Already selected by ${row.selectedElsewhere}`;
  if (seatsLeft <= 0) return 'Intake is full';
  return null;
}

function StatusBadges({ row }) {
  return (
    <div className="badges">
      {row.status === 'SELECTED' && <span className="badge badge-success">Selected</span>}
      {row.status !== 'SELECTED' &&
        (row.applied ? (
          <span className="badge badge-info">Applied</span>
        ) : (
          <span className="badge badge-muted">Not applied</span>
        ))}
      {!row.eligible && <span className="badge badge-danger">Not eligible</span>}
      {row.selectedElsewhere && (
        <span className="badge badge-warn" title="Selected by another organisation">
          Placed · {row.selectedElsewhere}
        </span>
      )}
    </div>
  );
}

export default function StudentTable({
  canEdit,
  rows,
  loading,
  mode,
  picked,
  seatsLeft,
  busyStudentId,
  onTogglePick,
  onTogglePickAll,
  onSelectOne,
  onUnselect,
  onViewCv,
}) {
  const pickable = rows.filter((r) => !blockReason(r, seatsLeft));
  const allPicked = pickable.length > 0 && pickable.every((r) => picked.has(r.studentId));

  if (loading) {
    return <div className="table-empty">Loading students…</div>;
  }
  if (rows.length === 0) {
    return (
      <div className="table-empty">
        {mode === 'eligible'
          ? 'No eligible students match these filters.'
          : 'No applications match these filters.'}
      </div>
    );
  }

  return (
    <div className="table-wrap">
      <table className="table">
        <thead>
          <tr>
            {canEdit && (
              <th className="col-check">
                <input
                  type="checkbox"
                  aria-label="Select all selectable students"
                  checked={allPicked}
                  disabled={pickable.length === 0}
                  onChange={() => onTogglePickAll(pickable.map((r) => r.studentId), !allPicked)}
                />
              </th>
            )}
            <th>Roll no.</th>
            <th>Name</th>
            <th>Domain</th>
            <th>Specialisation</th>
            <th className="num">CGPA</th>
            <th>{mode === 'applied' ? 'Applied on' : 'Status'}</th>
            {mode === 'applied' && <th>Status</th>}
            <th className="col-actions">Actions</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            const reason = blockReason(row, seatsLeft);
            const busy = busyStudentId === row.studentId;
            return (
              <tr key={row.studentId} className={row.status === 'SELECTED' ? 'row-selected' : ''}>
                {canEdit && (
                  <td className="col-check">
                    <input
                      type="checkbox"
                      aria-label={`Pick ${row.rollNumber}`}
                      checked={picked.has(row.studentId)}
                      disabled={Boolean(reason)}
                      title={reason || ''}
                      onChange={() => onTogglePick(row.studentId)}
                    />
                  </td>
                )}
                <td className="mono">{row.rollNumber}</td>
                <td>
                  <div className="cell-name">
                    <strong>{row.fullName}</strong>
                    <small>{row.email}</small>
                  </div>
                </td>
                <td>{row.domain?.name}</td>
                <td>{row.specialisation?.name || <span className="text-muted">—</span>}</td>
                <td className="num mono">{formatGrade(row.cgpa)}</td>
                {mode === 'applied' && <td>{formatDate(row.appliedAt)}</td>}
                <td>
                  <StatusBadges row={row} />
                </td>
                <td className="col-actions">
                  {row.hasCv && (
                    <button
                      type="button"
                      className="btn btn-small btn-ghost"
                      onClick={() => onViewCv(row)}
                    >
                      CV
                    </button>
                  )}
                  {!canEdit ? null : row.status === 'SELECTED' ? (
                    <button
                      type="button"
                      className="btn btn-small btn-danger-ghost"
                      disabled={busy}
                      onClick={() => onUnselect(row)}
                    >
                      {busy ? '…' : 'Undo'}
                    </button>
                  ) : (
                    <button
                      type="button"
                      className="btn btn-small btn-primary"
                      disabled={Boolean(reason) || busy}
                      title={reason || 'Select for this offer'}
                      onClick={() => onSelectOne(row)}
                    >
                      Select
                    </button>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

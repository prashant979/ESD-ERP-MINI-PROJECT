import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  getAppliedStudents,
  getDomains,
  getEligibleStudents,
  getOffer,
  getSpecialisations,
  openCv,
  selectStudents,
  unselectStudent,
} from '../api/placementApi.js';
import { errorMessage } from '../api/client.js';
import Alert from '../components/Alert.jsx';
import ConstraintChips from '../components/ConstraintChips.jsx';
import SeatMeter from '../components/SeatMeter.jsx';
import FilterBar from '../components/FilterBar.jsx';
import StudentTable from '../components/StudentTable.jsx';
import ConfirmModal from '../components/ConfirmModal.jsx';
import { formatDate } from '../utils/format.js';
import { useAuth } from '../context/AuthContext.jsx';

const EMPTY_FILTERS = { search: '', minGrade: '', domainId: '', specialisationId: '', status: '' };

/** Waits until the user stops typing before reloading. */
function useDebounced(value, delay = 300) {
  const [debounced, setDebounced] = useState(value);
  useEffect(() => {
    const t = setTimeout(() => setDebounced(value), delay);
    return () => clearTimeout(t);
  }, [value, delay]);
  return debounced;
}

export default function OfferDetailPage() {
  const { offerId } = useParams();
  const { isAdmin } = useAuth();

  const [offer, setOffer] = useState(null);
  const [offerError, setOfferError] = useState('');
  const [domains, setDomains] = useState([]);
  const [specialisations, setSpecialisations] = useState([]);

  const [tab, setTab] = useState('eligible');
  const [filters, setFilters] = useState(EMPTY_FILTERS);
  const debouncedFilters = useDebounced(filters);

  const [rows, setRows] = useState([]);
  const [rowsLoading, setRowsLoading] = useState(true);
  const [listError, setListError] = useState('');

  const [picked, setPicked] = useState(() => new Set());
  const [confirm, setConfirm] = useState(null); // list of rows to select
  const [busy, setBusy] = useState(false);
  const [busyStudentId, setBusyStudentId] = useState(null);
  const [notice, setNotice] = useState({ type: 'success', text: '' });

  const seatsLeft = offer ? offer.remainingSeats : 0;

  const loadOffer = useCallback(() => {
    return getOffer(offerId)
      .then((o) => {
        setOffer(o);
        setOfferError('');
      })
      .catch((err) => setOfferError(errorMessage(err)));
  }, [offerId]);

  const loadRows = useCallback(() => {
    setRowsLoading(true);
    setListError('');
    const { status, ...common } = debouncedFilters;
    const request =
      tab === 'eligible'
        ? getEligibleStudents(offerId, common)
        : getAppliedStudents(offerId, { ...common, status });
    return request
      .then((data) => setRows(data))
      .catch((err) => {
        setRows([]);
        setListError(errorMessage(err));
      })
      .finally(() => setRowsLoading(false));
  }, [offerId, tab, debouncedFilters]);

  // Offer details + dropdown values once per offer.
  useEffect(() => {
    loadOffer();
    Promise.all([getDomains(), getSpecialisations()])
      .then(([d, s]) => {
        setDomains(d);
        setSpecialisations(s);
      })
      .catch(() => {
        /* dropdowns just stay empty */
      });
  }, [loadOffer]);

  // Student list whenever the tab or filters change.
  useEffect(() => {
    loadRows();
  }, [loadRows]);

  // Picked rows are cleared when the list changes.
  useEffect(() => {
    setPicked(new Set());
  }, [tab, debouncedFilters, offerId]);

  const refreshAll = () => Promise.all([loadOffer(), loadRows()]);

  const pickedRows = useMemo(() => rows.filter((r) => picked.has(r.studentId)), [rows, picked]);

  const togglePick = (id) =>
    setPicked((prev) => {
      const next = new Set(prev);
      next.has(id) ? next.delete(id) : next.add(id);
      return next;
    });

  const togglePickAll = (ids, checked) =>
    setPicked((prev) => {
      const next = new Set(prev);
      ids.forEach((id) => (checked ? next.add(id) : next.delete(id)));
      return next;
    });

  const doSelect = async (comments) => {
    setBusy(true);
    try {
      const res = await selectStudents(
        offerId,
        confirm.map((r) => r.studentId),
        comments
      );
      setNotice({
        type: 'success',
        text: `Selected ${res.selectedRollNumbers.join(', ')} · ${res.remainingSeats} seat(s) left.`,
      });
      setConfirm(null);
      setPicked(new Set());
      await refreshAll();
    } catch (err) {
      setConfirm(null);
      setNotice({ type: 'error', text: errorMessage(err) });
      await refreshAll();
    } finally {
      setBusy(false);
    }
  };

  const doUnselect = async (row) => {
    if (!window.confirm(`Remove the selection of ${row.rollNumber} (${row.fullName})?`)) return;
    setBusyStudentId(row.studentId);
    try {
      await unselectStudent(offerId, row.studentId);
      setNotice({ type: 'success', text: `Selection of ${row.rollNumber} removed.` });
      await refreshAll();
    } catch (err) {
      setNotice({ type: 'error', text: errorMessage(err) });
    } finally {
      setBusyStudentId(null);
    }
  };

  const viewCv = async (row) => {
    try {
      await openCv(offerId, row.applicationId);
    } catch (err) {
      setNotice({ type: 'error', text: errorMessage(err) });
    }
  };

  if (offerError && !offer) {
    return (
      <div className="page">
        <Link to="/offers" className="back-link">
          ← All offers
        </Link>
        <Alert>{offerError}</Alert>
      </div>
    );
  }

  if (!offer) {
    return <div className="table-empty">Loading offer…</div>;
  }

  return (
    <div className="page">
      <Link to="/offers" className="back-link">
        ← All offers
      </Link>

      <section className="offer-hero">
        <div className="offer-hero-main">
          <span className="eyebrow">Offer #{offer.id} · posted {formatDate(offer.createdAt)}</span>
          <h1>
            {offer.organisation.name} <span className="text-muted">·</span> {offer.profile}
          </h1>
          {offer.description && <p className="offer-desc">{offer.description}</p>}
          <ConstraintChips
            domains={offer.domains}
            specialisations={offer.specialisations}
            minimumGrade={offer.minimumGrade}
          />
        </div>
        <aside className="offer-hero-side">
          <SeatMeter selected={offer.selectedCount} intake={offer.intake} />
          <dl className="hr-details">
            <dt>HR contact</dt>
            <dd>{offer.organisation.hrName || '—'}</dd>
            <dt>Email</dt>
            <dd>{offer.organisation.hrEmail || '—'}</dd>
            <dt>Phone</dt>
            <dd>{offer.organisation.hrPhone || '—'}</dd>
            <dt>Address</dt>
            <dd>{offer.organisation.address || '—'}</dd>
          </dl>
        </aside>
      </section>

      <Alert
        type={notice.type}
        onClose={notice.text ? () => setNotice({ ...notice, text: '' }) : undefined}
      >
        {notice.text}
      </Alert>

      <div className="tabs" role="tablist">
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'eligible'}
          className={`tab ${tab === 'eligible' ? 'is-active' : ''}`}
          onClick={() => setTab('eligible')}
        >
          Eligible <span className="tab-count">{offer.eligibleCount}</span>
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'applied'}
          className={`tab ${tab === 'applied' ? 'is-active' : ''}`}
          onClick={() => setTab('applied')}
        >
          Applied <span className="tab-count">{offer.appliedCount}</span>
        </button>
      </div>

      <FilterBar
        filters={filters}
        onChange={setFilters}
        onReset={() => setFilters(EMPTY_FILTERS)}
        domains={domains}
        specialisations={specialisations}
        showStatus={tab === 'applied'}
      />

      <div className="bulk-bar">
        <span className="text-muted">
          {rowsLoading ? 'Loading…' : `${rows.length} student(s)`}
          {picked.size > 0 && ` · ${picked.size} picked`}
        </span>
        {!isAdmin && (
          <span className="readonly-note">View only · your role is USER. Only ADMIN can select students.</span>
        )}
        {isAdmin && (
        <button
          type="button"
          className="btn btn-primary"
          disabled={picked.size === 0 || picked.size > seatsLeft}
          title={picked.size > seatsLeft ? `Only ${seatsLeft} seat(s) left` : ''}
          onClick={() => setConfirm(pickedRows)}
        >
          Select {picked.size || ''} student{picked.size === 1 ? '' : 's'}
        </button>
        )}
      </div>

      <Alert>{listError}</Alert>
      {!listError && (
        <StudentTable
          canEdit={isAdmin}
          rows={rows}
          loading={rowsLoading}
          mode={tab}
          picked={picked}
          seatsLeft={seatsLeft}
          busyStudentId={busyStudentId}
          onTogglePick={togglePick}
          onTogglePickAll={togglePickAll}
          onSelectOne={(row) => setConfirm([row])}
          onUnselect={doUnselect}
          onViewCv={viewCv}
        />
      )}

      <ConfirmModal
        open={Boolean(confirm)}
        title={`Select for ${offer.organisation.name} · ${offer.profile}`}
        students={confirm || []}
        busy={busy}
        onConfirm={doSelect}
        onCancel={() => setConfirm(null)}
      />
    </div>
  );
}

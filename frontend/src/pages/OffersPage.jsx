import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { getOffers } from '../api/placementApi.js';
import { errorMessage } from '../api/client.js';
import Alert from '../components/Alert.jsx';
import ConstraintChips from '../components/ConstraintChips.jsx';
import SeatMeter from '../components/SeatMeter.jsx';

export default function OffersPage() {
  const [offers, setOffers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [query, setQuery] = useState('');

  useEffect(() => {
    getOffers()
      .then(setOffers)
      .catch((err) => setError(errorMessage(err)))
      .finally(() => setLoading(false));
  }, []);

  const visible = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return offers;
    return offers.filter(
      (o) => o.organisationName.toLowerCase().includes(q) || o.profile.toLowerCase().includes(q)
    );
  }, [offers, query]);

  const totals = useMemo(
    () =>
      offers.reduce(
        (t, o) => ({
          intake: t.intake + o.intake,
          applied: t.applied + o.appliedCount,
          selected: t.selected + o.selectedCount,
        }),
        { intake: 0, applied: 0, selected: 0 }
      ),
    [offers]
  );

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1>Organisation offers</h1>
          <p className="text-muted">Pick an offer to review eligible and applied students.</p>
        </div>
        <input
          type="search"
          className="search-input"
          placeholder="Search organisation or role"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
      </div>

      {!loading && !error && (
        <div className="stats">
          <div className="stat">
            <span>Offers</span>
            <strong>{offers.length}</strong>
          </div>
          <div className="stat">
            <span>Total intake</span>
            <strong>{totals.intake}</strong>
          </div>
          <div className="stat">
            <span>Applications</span>
            <strong>{totals.applied}</strong>
          </div>
          <div className="stat">
            <span>Selected</span>
            <strong>{totals.selected}</strong>
          </div>
        </div>
      )}

      <Alert>{error}</Alert>
      {loading && <div className="table-empty">Loading offers…</div>}
      {!loading && !error && visible.length === 0 && (
        <div className="table-empty">No offers match “{query}”.</div>
      )}

      <div className="offer-grid">
        {visible.map((o) => (
          <Link key={o.id} to={`/offers/${o.id}`} className="offer-card">
            <div className="offer-card-head">
              <div>
                <h3>{o.organisationName}</h3>
                <p>{o.profile}</p>
              </div>
              <span className="offer-arrow" aria-hidden>
                →
              </span>
            </div>
            <ConstraintChips
              domains={o.domains}
              specialisations={o.specialisations}
              minimumGrade={o.minimumGrade}
            />
            <div className="offer-counts">
              <span>
                <strong>{o.eligibleCount}</strong> eligible
              </span>
              <span>
                <strong>{o.appliedCount}</strong> applied
              </span>
            </div>
            <SeatMeter selected={o.selectedCount} intake={o.intake} />
          </Link>
        ))}
      </div>
    </div>
  );
}

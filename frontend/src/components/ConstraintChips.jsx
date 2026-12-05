import { formatGrade } from '../utils/format.js';

/** Shows an offer's rules. Empty list = open to all. */
export default function ConstraintChips({ domains, specialisations, minimumGrade }) {
  return (
    <div className="chips">
      {domains.length === 0 ? (
        <span className="chip chip-open">All domains</span>
      ) : (
        domains.map((d) => (
          <span key={`d${d.id}`} className="chip chip-domain" title={d.code}>
            {d.name}
          </span>
        ))
      )}
      {specialisations.length === 0 ? (
        <span className="chip chip-open">All specialisations</span>
      ) : (
        specialisations.map((s) => (
          <span key={`s${s.id}`} className="chip chip-spec">
            {s.name}
          </span>
        ))
      )}
      <span className={`chip ${minimumGrade == null ? 'chip-open' : 'chip-grade'}`}>
        {minimumGrade == null ? 'No grade cut-off' : `CGPA ≥ ${formatGrade(minimumGrade)}`}
      </span>
    </div>
  );
}

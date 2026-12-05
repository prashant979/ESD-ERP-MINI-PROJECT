/** Filters for the student lists. All fields are optional. */
export default function FilterBar({ filters, onChange, onReset, domains, specialisations, showStatus }) {
  const set = (key) => (e) => onChange({ ...filters, [key]: e.target.value });

  return (
    <div className="filter-bar">
      <label className="field field-grow">
        <span>Search</span>
        <input
          type="search"
          placeholder="Roll number or name"
          value={filters.search}
          onChange={set('search')}
          maxLength={50}
        />
      </label>
      <label className="field">
        <span>Min CGPA</span>
        <input
          type="number"
          min="0"
          max="10"
          step="0.1"
          placeholder="e.g. 8.0"
          value={filters.minGrade}
          onChange={set('minGrade')}
        />
      </label>
      <label className="field">
        <span>Domain</span>
        <select value={filters.domainId} onChange={set('domainId')}>
          <option value="">All</option>
          {domains.map((d) => (
            <option key={d.id} value={d.id}>
              {d.name}
            </option>
          ))}
        </select>
      </label>
      <label className="field">
        <span>Specialisation</span>
        <select value={filters.specialisationId} onChange={set('specialisationId')}>
          <option value="">All</option>
          {specialisations.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name}
            </option>
          ))}
        </select>
      </label>
      {showStatus && (
        <label className="field">
          <span>Status</span>
          <select value={filters.status} onChange={set('status')}>
            <option value="">All</option>
            <option value="APPLIED">Applied</option>
            <option value="SELECTED">Selected</option>
          </select>
        </label>
      )}
      <button type="button" className="btn btn-ghost filter-reset" onClick={onReset}>
        Reset
      </button>
    </div>
  );
}

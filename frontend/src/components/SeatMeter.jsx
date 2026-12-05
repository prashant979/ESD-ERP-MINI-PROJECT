export default function SeatMeter({ selected, intake }) {
  const pct = intake > 0 ? Math.min(100, Math.round((selected / intake) * 100)) : 0;
  const full = selected >= intake;
  return (
    <div className="seat-meter" title={`${selected} of ${intake} seats filled`}>
      <div className="seat-meter-label">
        <span>
          <strong>{selected}</strong> / {intake} selected
        </span>
        <span className={full ? 'text-danger' : 'text-muted'}>
          {full ? 'Intake full' : `${intake - selected} left`}
        </span>
      </div>
      <div className="seat-meter-track">
        <div className={`seat-meter-fill ${full ? 'is-full' : ''}`} style={{ width: `${pct}%` }} />
      </div>
    </div>
  );
}

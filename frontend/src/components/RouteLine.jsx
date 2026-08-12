import './RouteLine.css';

export default function RouteLine({ stations, originId, destId, onSelectStation }) {
  if (!stations.length) return null;

  const maxDistance = Number(stations[stations.length - 1].distanceKm);
  const originIdx = stations.findIndex((s) => s.id === originId);
  const destIdx = stations.findIndex((s) => s.id === destId);

  const originStation = originIdx >= 0 ? stations[originIdx] : null;
  const destStation = destIdx >= 0 ? stations[destIdx] : null;

  const segLeftPct = originStation ? (Number(originStation.distanceKm) / maxDistance) * 100 : 0;
  const segRightPct = destStation ? (Number(destStation.distanceKm) / maxDistance) * 100 : 0;

  function handleClick(station, idx) {
    if (originIdx < 0) {
      onSelectStation({ origin: station.id, dest: null });
      return;
    }
    if (destIdx < 0) {
      if (idx === originIdx) {
        onSelectStation({ origin: null, dest: null });
      } else if (idx > originIdx) {
        onSelectStation({ origin: originId, dest: station.id });
      } else {
        onSelectStation({ origin: station.id, dest: null });
      }
      return;
    }
    // both already set - clicking starts a fresh selection
    onSelectStation({ origin: station.id, dest: null });
  }

  return (
    <div className="route-line-wrap">
      <div className="route-line">
        <div className="route-track" />
        {originStation && destStation && (
          <div
            className="route-track-active"
            style={{ left: `${segLeftPct}%`, width: `${segRightPct - segLeftPct}%` }}
          />
        )}
        {stations.map((s, idx) => {
          const isOrigin = s.id === originId;
          const isDest = s.id === destId;
          const isBetween =
            originIdx >= 0 && destIdx >= 0 && idx > originIdx && idx < destIdx;
          const pct = (Number(s.distanceKm) / maxDistance) * 100;
          return (
            <button
              key={s.id}
              type="button"
              className={`route-stop ${isOrigin ? 'is-origin' : ''} ${isDest ? 'is-dest' : ''} ${isBetween ? 'is-between' : ''}`}
              style={{ left: `${pct}%` }}
              onClick={() => handleClick(s, idx)}
              aria-pressed={isOrigin || isDest}
              aria-label={`${s.name}${isOrigin ? ' (origin)' : ''}${isDest ? ' (destination)' : ''}`}
            >
              <span className="route-stop-dot" />
              <span className={`route-stop-label ${idx % 2 === 0 ? 'label-below' : 'label-above'}`}>
                {s.name}
              </span>
            </button>
          );
        })}
      </div>
    </div>
  );
}

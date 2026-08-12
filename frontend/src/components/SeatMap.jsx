import './SeatMap.css';

export default function SeatMap({ seats, selectedSeatId, onSelectSeat }) {
  const byCoach = seats.reduce((acc, seat) => {
    (acc[seat.coachNumber] ||= []).push(seat);
    return acc;
  }, {});

  const coachNumbers = Object.keys(byCoach).sort();

  return (
    <div className="seat-map">
      {coachNumbers.map((coachNumber) => (
        <div key={coachNumber} className="coach-block">
          <div className="coach-label">Coach {coachNumber}</div>
          <div className="coach-grid">
            {byCoach[coachNumber].map((seat) => {
              const isSelected = seat.seatId === selectedSeatId;
              const state = isSelected ? 'selected' : seat.available ? 'available' : 'booked';
              return (
                <button
                  key={seat.seatId}
                  type="button"
                  className={`seat seat-${state}`}
                  disabled={!seat.available}
                  onClick={() => onSelectSeat(seat)}
                  aria-pressed={isSelected}
                  aria-label={`Seat ${seat.seatNumber}, coach ${coachNumber}, ${seat.available ? 'available' : 'already booked'}`}
                >
                  {seat.seatNumber}
                </button>
              );
            })}
          </div>
        </div>
      ))}

      <div className="seat-legend">
        <span className="legend-item"><span className="seat seat-available legend-swatch" />Available</span>
        <span className="legend-item"><span className="seat seat-selected legend-swatch" />Selected</span>
        <span className="legend-item"><span className="seat seat-booked legend-swatch" />Already booked</span>
      </div>
    </div>
  );
}

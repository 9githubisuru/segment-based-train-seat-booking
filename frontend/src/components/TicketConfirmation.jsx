import './Ticket.css';

export default function TicketConfirmation({ booking, onBookAnother }) {
  return (
    <div className="ticket ticket-confirmed">
      <div className="ticket-top">
        <span className="ticket-stamp">Confirmed</span>
        <div className="ticket-row ticket-row-stations">
          <div>
            <div className="ticket-station">{booking.originStationName}</div>
          </div>
          <div className="ticket-arrow">→</div>
          <div>
            <div className="ticket-station">{booking.destStationName}</div>
          </div>
        </div>
        <div className="ticket-row">
          <span className="ticket-label">Seat</span>
          <span className="ticket-value">Coach {booking.coachNumber} · Seat {booking.seatNumber}</span>
        </div>
        <div className="ticket-row ticket-fare-row">
          <span className="ticket-label">Fare paid</span>
          <span className="ticket-fare">LKR {Number(booking.fare).toFixed(2)}</span>
        </div>
      </div>

      <div className="ticket-perforation" aria-hidden="true">
        {Array.from({ length: 28 }).map((_, i) => <span key={i} />)}
      </div>

      <div className="ticket-confirmation-footer">
        <div className="booking-id">Booking #{booking.bookingId}</div>
        <button type="button" className="btn-secondary" onClick={onBookAnother}>
          Book another seat
        </button>
      </div>
    </div>
  );
}

import { useState } from 'react';
import './Ticket.css';

export default function BookingPanel({ seat, origin, destination, distanceKm, onSubmit, submitting, error }) {
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');

  function handleSubmit(e) {
    e.preventDefault();
    onSubmit({ passengerName: name.trim(), passengerEmail: email.trim() });
  }

  return (
    <div className="ticket">
      <div className="ticket-top">
        <div className="ticket-row">
          <span className="ticket-label">Route</span>
          <span className="ticket-value">Colombo Fort – Badulla</span>
        </div>
        <div className="ticket-row ticket-row-stations">
          <div>
            <div className="ticket-station">{origin.name}</div>
            <div className="ticket-sub">km {Number(origin.distanceKm).toFixed(0)}</div>
          </div>
          <div className="ticket-arrow">→</div>
          <div>
            <div className="ticket-station">{destination.name}</div>
            <div className="ticket-sub">km {Number(destination.distanceKm).toFixed(0)}</div>
          </div>
        </div>
        <div className="ticket-row">
          <span className="ticket-label">Distance</span>
          <span className="ticket-value">{Number(distanceKm).toFixed(0)} km</span>
        </div>
        <div className="ticket-row">
          <span className="ticket-label">Seat</span>
          <span className="ticket-value">Coach {seat.coachNumber} · Seat {seat.seatNumber}</span>
        </div>
        <div className="ticket-row ticket-fare-row">
          <span className="ticket-label">Fare</span>
          <span className="ticket-fare">LKR {Number(seat.fare).toFixed(2)}</span>
        </div>
      </div>

      <div className="ticket-perforation" aria-hidden="true">
        {Array.from({ length: 28 }).map((_, i) => <span key={i} />)}
      </div>

      <form className="ticket-bottom" onSubmit={handleSubmit}>
        <label className="field">
          <span className="field-label">Passenger name</span>
          <input
            type="text"
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="As it appears on ID"
          />
        </label>
        <label className="field">
          <span className="field-label">Email</span>
          <input
            type="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="you@example.com"
          />
        </label>

        {error && <div className="ticket-error" role="alert">{error}</div>}

        <button type="submit" className="btn-confirm" disabled={submitting}>
          {submitting ? 'Booking…' : 'Confirm booking'}
        </button>
      </form>
    </div>
  );
}

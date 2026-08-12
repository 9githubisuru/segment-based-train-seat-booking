import { useEffect, useState, useCallback } from 'react';
import { api, ApiError } from './api/client';
import RouteLine from './components/RouteLine';
import SeatMap from './components/SeatMap';
import BookingPanel from './components/BookingPanel';
import TicketConfirmation from './components/TicketConfirmation';
import './App.css';

export default function App() {
  const [journey, setJourney] = useState(null);
  const [stations, setStations] = useState([]);
  const [trainRun, setTrainRun] = useState(null);
  const [initError, setInitError] = useState(null);

  const [originId, setOriginId] = useState(null);
  const [destId, setDestId] = useState(null);

  const [availability, setAvailability] = useState(null);
  const [availabilityLoading, setAvailabilityLoading] = useState(false);
  const [availabilityError, setAvailabilityError] = useState(null);

  const [selectedSeat, setSelectedSeat] = useState(null);
  const [booking, setBooking] = useState(null);
  const [bookingSubmitting, setBookingSubmitting] = useState(false);
  const [bookingError, setBookingError] = useState(null);

  // Bootstrap: journey -> stations + train run
  useEffect(() => {
    (async () => {
      try {
        const journeys = await api.listJourneys();
        if (!journeys.length) {
          setInitError('No journeys are configured yet.');
          return;
        }
        const j = journeys[0];
        setJourney(j);

        const [stationList, run] = await Promise.all([
          api.listStations(j.id),
          api.getTrainRun(j.id),
        ]);
        setStations(stationList);
        setTrainRun(run);
      } catch (err) {
        setInitError(
          err instanceof ApiError
            ? err.message
            : 'Could not reach the booking service. Is the backend running?'
        );
      }
    })();
  }, []);

  const fetchAvailability = useCallback(async (o, d) => {
    if (!trainRun || !o || !d) return;
    setAvailabilityLoading(true);
    setAvailabilityError(null);
    setSelectedSeat(null);
    try {
      const result = await api.getAvailability(trainRun.id, o, d);
      setAvailability(result);
    } catch (err) {
      setAvailability(null);
      setAvailabilityError(err instanceof ApiError ? err.message : 'Could not load seat availability.');
    } finally {
      setAvailabilityLoading(false);
    }
  }, [trainRun]);

  function handleSelectStation({ origin, dest }) {
    setOriginId(origin);
    setDestId(dest);
    setAvailability(null);
    setSelectedSeat(null);
    setBookingError(null);
    if (origin && dest) {
      fetchAvailability(origin, dest);
    }
  }

  async function handleSubmitBooking({ passengerName, passengerEmail }) {
    setBookingSubmitting(true);
    setBookingError(null);
    try {
      const result = await api.createBooking(trainRun.id, {
        seatId: selectedSeat.seatId,
        originStationId: originId,
        destStationId: destId,
        passengerName,
        passengerEmail,
      });
      setBooking(result);
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        setBookingError('That seat was just booked by someone else for this leg. Pick another seat below.');
        setSelectedSeat(null);
        fetchAvailability(originId, destId); // refresh so the taken seat shows as booked
      } else if (err instanceof ApiError) {
        setBookingError(err.message);
      } else {
        setBookingError('Something went wrong submitting the booking. Please try again.');
      }
    } finally {
      setBookingSubmitting(false);
    }
  }

  function resetAll() {
    setOriginId(null);
    setDestId(null);
    setAvailability(null);
    setSelectedSeat(null);
    setBooking(null);
    setBookingError(null);
  }

  const origin = stations.find((s) => s.id === originId);
  const destination = stations.find((s) => s.id === destId);

  return (
    <div className="app">
      <header className="app-header">
        <div className="app-header-inner">
          <div className="brand">
            <span className="brand-mark">✦</span>
            <div>
              <h1>Colombo Fort – Badulla</h1>
              <p className="brand-sub">Reserved seat booking · scenic hill line</p>
            </div>
          </div>
          {trainRun && (
            <div className="run-date">
              <span className="run-date-label">Departure</span>
              <span className="run-date-value">{trainRun.runDate}</span>
            </div>
          )}
        </div>
      </header>

      <main className="app-main">
        {initError && (
          <div className="banner banner-error">{initError}</div>
        )}

        {!initError && !trainRun && (
          <div className="banner banner-neutral">Loading route…</div>
        )}

        {trainRun && (
          <>
            <section className="panel">
              <h2 className="panel-title">1. Choose your journey</h2>
              <p className="panel-hint">
                Tap a station to set your origin, then tap another to set your destination.
              </p>
              <RouteLine
                stations={stations}
                originId={originId}
                destId={destId}
                onSelectStation={handleSelectStation}
              />
              {origin && destId && (
                <button type="button" className="btn-text" onClick={resetAll}>
                  Reset selection
                </button>
              )}
            </section>

            {origin && destination && (
              <section className="panel">
                <h2 className="panel-title">2. Pick a seat</h2>
                <p className="panel-hint">
                  {origin.name} → {destination.name} · reserved coaches only
                </p>

                {availabilityLoading && <div className="banner banner-neutral">Checking seat availability…</div>}
                {availabilityError && <div className="banner banner-error">{availabilityError}</div>}

                {availability && !availabilityLoading && (
                  <SeatMap
                    seats={availability.seats}
                    selectedSeatId={selectedSeat?.seatId}
                    onSelectSeat={(seat) => { setSelectedSeat(seat); setBookingError(null); }}
                  />
                )}
              </section>
            )}

            {selectedSeat && !booking && (
              <section className="panel panel-booking">
                <h2 className="panel-title">3. Confirm your ticket</h2>
                <BookingPanel
                  seat={selectedSeat}
                  origin={origin}
                  destination={destination}
                  distanceKm={availability.distanceKm}
                  onSubmit={handleSubmitBooking}
                  submitting={bookingSubmitting}
                  error={bookingError}
                />
              </section>
            )}

            {booking && (
              <section className="panel panel-booking">
                <h2 className="panel-title">Your ticket</h2>
                <TicketConfirmation booking={booking} onBookAnother={resetAll} />
              </section>
            )}
          </>
        )}
      </main>

      <footer className="app-footer">
        Segment-based booking — the same seat can be sold again once your leg ends.
      </footer>
    </div>
  );
}

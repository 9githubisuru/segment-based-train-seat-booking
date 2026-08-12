const BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

class ApiError extends Error {
  constructor(status, body) {
    super(body?.message || `Request failed with status ${status}`);
    this.status = status;
    this.body = body;
  }
}

async function request(path, options = {}) {
  const res = await fetch(`${BASE_URL}${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });

  if (!res.ok) {
    let body = null;
    try { body = await res.json(); } catch { /* no JSON body */ }
    throw new ApiError(res.status, body);
  }

  if (res.status === 204) return null;
  return res.json();
}

export const api = {
  listJourneys: () => request('/journeys'),
  listStations: (journeyId) => request(`/journeys/${journeyId}/stations`),
  getTrainRun: (journeyId, date) =>
    request(`/journeys/${journeyId}/train-runs${date ? `?date=${date}` : ''}`),
  getAvailability: (trainRunId, originStationId, destStationId) =>
    request(`/train-runs/${trainRunId}/availability?originStationId=${originStationId}&destStationId=${destStationId}`),
  createBooking: (trainRunId, payload) =>
    request(`/train-runs/${trainRunId}/bookings`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};

export { ApiError };

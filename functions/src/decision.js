// Pure booking-decision logic (no Firebase here), so it can be unit tested easily.
//
// Words used below:
//   request  = a booking with status "Pending":
//              { id, startHour, endHour, requestedAtMillis }
//   taken    = the room's map of confirmed hours, stored on the room document:
//              { "2026-12-16": { "10": "<bookingId>", "11": "<bookingId>" }, ... }

export const STATUS = Object.freeze({
  PENDING: 'Pending',
  CONFIRMED: 'Confirmed',
  REJECTED: 'Rejected',
});

export const FIRST_HOUR = 8;   // first booking may start at 08:00
export const LAST_HOUR = 20;   // last booking must end by 20:00
export const MAX_HOURS = 3;    // a booking is at most 3 hours long

/** The start hours a booking covers: 10–12 → [10, 11]. */
export function hoursOf(startHour, endHour) {
  const hours = [];
  for (let h = startHour; h < endHour; h++) hours.push(h);
  return hours;
}

/** "10:00–12:00" */
export function timeRangeLabel(startHour, endHour) {
  const pad = (h) => String(h).padStart(2, '0');
  return `${pad(startHour)}:00–${pad(endHour)}:00`;
}

/** Checks the time range again on the server. Returns a reason, or null when it is valid. */
export function validateTimeRange(startHour, endHour) {
  if (!Number.isInteger(startHour) || !Number.isInteger(endHour)) return 'Start and end must be whole hours.';
  if (startHour < FIRST_HOUR || endHour > LAST_HOUR) return 'Rooms can only be booked between 08:00 and 20:00.';
  if (endHour <= startHour) return 'End time must be after start time.';
  if (endHour - startHour > MAX_HOURS) return `A booking can be at most ${MAX_HOURS} hours.`;
  return null;
}

/**
 * The fixed order in which requests are decided: earliest request time first,
 * and for exactly the same time, the smaller document id first.
 * This makes the result the same no matter in which order the function runs.
 */
export function compareRequests(a, b) {
  if (a.requestedAtMillis !== b.requestedAtMillis) return a.requestedAtMillis - b.requestedAtMillis;
  return a.id < b.id ? -1 : a.id > b.id ? 1 : 0;
}

/** Removes every hour held by one of these booking ids, on any date. Returns a new map. */
export function releaseBookings(taken, bookingIds) {
  const ids = new Set(bookingIds);
  const result = {};
  for (const [date, hours] of Object.entries(taken ?? {})) {
    const kept = {};
    for (const [hour, id] of Object.entries(hours ?? {})) {
      if (!ids.has(id)) kept[hour] = id;
    }
    if (Object.keys(kept).length > 0) result[date] = kept;
  }
  return result;
}

/**
 * Decides all pending requests of ONE room on ONE date, in the fixed order.
 * A request is confirmed when its time range is valid and none of its hours is
 * already taken (by an earlier confirmed booking or by a request confirmed
 * just before it in this run). Otherwise it is rejected with a reason.
 *
 * @returns {{ decisions: {id: string, status: string, reason: string}[], taken: object }}
 */
export function decideRequests({ date, requests, taken, roomExists = true }) {
  const newTaken = releaseBookings(taken, requests.map((r) => r.id));
  const day = { ...(newTaken[date] ?? {}) };
  const decisions = [];

  for (const request of [...requests].sort(compareRequests)) {
    const invalid = roomExists ? validateTimeRange(request.startHour, request.endHour) : 'This room does not exist.';
    if (invalid) {
      decisions.push({ id: request.id, status: STATUS.REJECTED, reason: invalid });
      continue;
    }
    const clash = hoursOf(request.startHour, request.endHour).find((h) => day[String(h)] !== undefined);
    if (clash !== undefined) {
      decisions.push({
        id: request.id,
        status: STATUS.REJECTED,
        reason: `The room is already booked at ${timeRangeLabel(clash, clash + 1)}.`,
      });
      continue;
    }
    for (const h of hoursOf(request.startHour, request.endHour)) day[String(h)] = request.id;
    decisions.push({
      id: request.id,
      status: STATUS.CONFIRMED,
      reason: `Confirmed: ${timeRangeLabel(request.startHour, request.endHour)} was free.`,
    });
  }

  if (Object.keys(day).length > 0) newTaken[date] = day;
  else delete newTaken[date];
  return { decisions, taken: newTaken };
}

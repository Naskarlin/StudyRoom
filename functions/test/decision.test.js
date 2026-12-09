// Lab 3 unit tests for the server-side booking decision (src/decision.js).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  compareRequests, decideRequests, hoursOf, releaseBookings, STATUS, timeRangeLabel, validateTimeRange,
} from '../src/decision.js';

const DATE = '2026-12-16';
const req = (id, startHour, endHour, requestedAtMillis = 1000) => ({ id, startHour, endHour, requestedAtMillis });
const statusOf = (decisions, id) => decisions.find((d) => d.id === id).status;

test('1. hoursOf lists the start hours a booking covers', () => {
  assert.deepEqual(hoursOf(10, 12), [10, 11]);
  assert.deepEqual(hoursOf(19, 20), [19]);
});

test('2. timeRangeLabel formats hours with two digits', () => {
  assert.equal(timeRangeLabel(8, 10), '08:00–10:00');
});

test('3. validateTimeRange accepts 1 to 3 hours between 08:00 and 20:00', () => {
  assert.equal(validateTimeRange(8, 9), null);
  assert.equal(validateTimeRange(17, 20), null);
});

test('4. validateTimeRange rejects end before or equal to start (cross-field rule)', () => {
  assert.equal(validateTimeRange(12, 12), 'End time must be after start time.');
  assert.equal(validateTimeRange(12, 10), 'End time must be after start time.');
});

test('5. validateTimeRange rejects times outside opening hours, too long, or not whole hours', () => {
  assert.match(validateTimeRange(7, 9), /08:00 and 20:00/);
  assert.match(validateTimeRange(19, 21), /08:00 and 20:00/);
  assert.match(validateTimeRange(9, 13), /at most 3 hours/);
  assert.match(validateTimeRange(9.5, 11), /whole hours/);
});

test('6. a request for a free time is Confirmed and its hours become taken', () => {
  const { decisions, taken } = decideRequests({ date: DATE, requests: [req('b1', 10, 12)], taken: {} });
  assert.equal(statusOf(decisions, 'b1'), STATUS.CONFIRMED);
  assert.deepEqual(taken, { [DATE]: { 10: 'b1', 11: 'b1' } });
});

test('7. a request overlapping a confirmed booking is Rejected with a reason', () => {
  const existing = { [DATE]: { 11: 'old' } };
  const { decisions, taken } = decideRequests({ date: DATE, requests: [req('b1', 10, 12)], taken: existing });
  assert.equal(statusOf(decisions, 'b1'), STATUS.REJECTED);
  assert.equal(decisions[0].reason, 'The room is already booked at 11:00–12:00.');
  assert.deepEqual(taken, existing);
});

test('8. back-to-back bookings do not conflict (end hour is not included)', () => {
  const { decisions } = decideRequests({ date: DATE, requests: [req('b2', 12, 13)], taken: { [DATE]: { 10: 'b1', 11: 'b1' } } });
  assert.equal(statusOf(decisions, 'b2'), STATUS.CONFIRMED);
});

test('9. the same hours on another date do not conflict', () => {
  const { decisions } = decideRequests({ date: DATE, requests: [req('b1', 10, 11)], taken: { '2026-12-17': { 10: 'x' } } });
  assert.equal(statusOf(decisions, 'b1'), STATUS.CONFIRMED);
});

test('10. simultaneous overlapping requests: exactly one Confirmed, the earliest request', () => {
  const requests = [req('c', 10, 11, 3000), req('a', 10, 12, 1000), req('b', 11, 12, 2000)];
  const { decisions } = decideRequests({ date: DATE, requests, taken: {} });
  assert.equal(statusOf(decisions, 'a'), STATUS.CONFIRMED);
  assert.equal(statusOf(decisions, 'b'), STATUS.REJECTED);
  assert.equal(statusOf(decisions, 'c'), STATUS.REJECTED);
  assert.equal(decisions.filter((d) => d.status === STATUS.CONFIRMED).length, 1);
});

test('11. the result does not depend on the order the requests arrive in', () => {
  const requests = [req('a', 10, 12, 1000), req('b', 11, 12, 2000), req('c', 10, 11, 3000), req('d', 14, 15, 1500)];
  const expected = decideRequests({ date: DATE, requests, taken: {} });
  for (const order of [[3, 2, 1, 0], [1, 3, 0, 2], [2, 0, 3, 1]]) {
    const shuffled = order.map((i) => requests[i]);
    assert.deepEqual(decideRequests({ date: DATE, requests: shuffled, taken: {} }), expected);
  }
});

test('12. same request time: the smaller document id wins (tie-break)', () => {
  const { decisions } = decideRequests({ date: DATE, requests: [req('zzz', 10, 11, 5000), req('aaa', 10, 11, 5000)], taken: {} });
  assert.equal(statusOf(decisions, 'aaa'), STATUS.CONFIRMED);
  assert.equal(statusOf(decisions, 'zzz'), STATUS.REJECTED);
  assert.ok(compareRequests(req('aaa', 0, 0, 5000), req('zzz', 0, 0, 5000)) < 0);
});

test('13. non-overlapping simultaneous requests are all Confirmed', () => {
  const requests = [req('a', 8, 10, 1), req('b', 10, 11, 2), req('c', 15, 18, 3)];
  const { decisions } = decideRequests({ date: DATE, requests, taken: {} });
  assert.deepEqual(decisions.map((d) => d.status), [STATUS.CONFIRMED, STATUS.CONFIRMED, STATUS.CONFIRMED]);
});

test('14. an invalid time range is Rejected by the server even if it reaches it', () => {
  const { decisions, taken } = decideRequests({ date: DATE, requests: [req('b1', 9, 14)], taken: {} });
  assert.equal(statusOf(decisions, 'b1'), STATUS.REJECTED);
  assert.deepEqual(taken, {});
});

test('15. a request for a room that does not exist is Rejected', () => {
  const { decisions } = decideRequests({ date: DATE, requests: [req('b1', 10, 11)], taken: {}, roomExists: false });
  assert.equal(decisions[0].status, STATUS.REJECTED);
  assert.equal(decisions[0].reason, 'This room does not exist.');
});

test('16. an edited booking first gives up its old hours, so it does not conflict with itself', () => {
  // b1 was confirmed for 10–12 on DATE and is now edited to 11–13 on the same day.
  const { decisions, taken } = decideRequests({ date: DATE, requests: [req('b1', 11, 13)], taken: { [DATE]: { 10: 'b1', 11: 'b1' } } });
  assert.equal(statusOf(decisions, 'b1'), STATUS.CONFIRMED);
  assert.deepEqual(taken, { [DATE]: { 11: 'b1', 12: 'b1' } });
});

test('17. releaseBookings frees a booking on every date and drops empty dates', () => {
  const taken = { '2026-12-16': { 10: 'b1', 11: 'b2' }, '2026-12-17': { 9: 'b1' } };
  assert.deepEqual(releaseBookings(taken, ['b1']), { '2026-12-16': { 11: 'b2' } });
  assert.deepEqual(releaseBookings(undefined, ['b1']), {});
});

# Usability test — TEMPLATE

> Copy to `docs/usability-test-results.md`. Use **real participants** (not team members if the lab asks for that) and record what actually happened. Get consent before recording anything.

## Plan
- **Goal:** can new users find a room, book it, and change or delete their booking without help?
- **Participants:** … (number, background such as "students who have never used the app")
- **Setup:** debug build on the Android emulator with the local backend (`cd backend && npm run emulators`), test account `anna@studyroom.test` / `test1234`
- **Method:** think-aloud; the facilitator does not help; time each task

## Tasks
| # | Task given to the participant | Success means |
|---|---|---|
| T1 | "Log in with the test account." | Rooms screen shown |
| T2 | "Book Room B201 tomorrow from 14:00 to 16:00 for group study." | Booking sent, status visible |
| T3 | "Check whether your booking was confirmed." | Opens My bookings, reads the status |
| T4 | "Change your booking to 15:00–17:00." | Edit saved |
| T5 | "Delete the booking." | Deleted after the confirmation |
| T6 | "Try to book a time that is already taken." | Understands why it is not possible |

## Results (one row per participant and task)
| Participant | Task | Success (yes/partly/no) | Time (s) | Errors / hesitations | Quotes |
|---|---|---|---|---|---|
| P1 | T1 | | | | |

## Findings and changes
| Finding | Severity (low/med/high) | Change made (Issue/PR) |
|---|---|---|
| … | … | #… |

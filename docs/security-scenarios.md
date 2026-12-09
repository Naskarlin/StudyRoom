# Server-side access-control scenarios

All scenarios are automated in `backend/tests/rules.test.js` and run against the Firestore emulator (`cd backend && npm run test:rules`, and in CI).

> The official Lab 2 document lists **8** scenarios and Lab 3 adds **3** (11 total). Fill in the **Official #** column once the documents are in `docs/labs/`. Until then, the numbers below are this project's own.

| Our # | Scenario | Expected | Test name(s) | Official # |
|---|---|---|---|---|
| S1 | A signed-out visitor reads profiles, rooms or bookings | Denied | `signed-out visitors cannot read profiles` / `…rooms` / `…bookings` | |
| S2 | A user reads another user's profile | Denied | `a user cannot read another user's profile` | |
| S3 | A user reads or lists another user's bookings | Denied | `a user cannot read another user's booking`, `listing all bookings is denied`, `listing another user's bookings is denied` | |
| S4 | A user creates a booking in someone else's name | Denied | `cannot create a request in the name of another user` | |
| S5 | A user edits another user's booking | Denied | `a user cannot edit another user's booking` | |
| S6 | A user deletes another user's booking | Denied | `a user cannot cancel another user's booking` | |
| S7 | A user writes invalid data (end before start, too long, bad times, extra or missing fields, client time) | Denied | `end time must be after start time (cross-field)`, `times must be whole hours…`, `purpose must be 3 to 100…`, `extra fields…`, `missing fields…`, `requestedAt and createdAt must be the server time` | |
| S8 | A user changes rooms (create, update, delete) | Denied | `the app cannot create, change or delete rooms` | |
| S9 | **Lab 3:** the app creates a booking that is already Confirmed or Rejected | Denied | `S9: the app cannot create a booking that is already Confirmed or Rejected` | |
| S10 | **Lab 3:** the owner sets their own booking to Confirmed or Rejected | Denied | `S10: the owner cannot change their own booking to Confirmed or Rejected` | |
| S11 | **Lab 3:** the app writes decision fields or the room availability map | Denied | `S11: the app cannot write decision fields or the room availability map` | |

Allowed cases are tested too: own profile, reading rooms, own booking read/list/create/edit/delete, slots 8 and 19, and so on.

## Manual check in the Firebase console (Rules Playground)
After publishing `firestore.rules` to the real project, try S3, S6 and S10 in **Firestore → Rules → Rules Playground** and record the results here:

| Scenario | Date | Result (Allowed/Denied) | Screenshot |
|---|---|---|---|
| S3 | | | |
| S6 | | | |
| S10 | | | |

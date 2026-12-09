# Requirements traceability

Status of every lab requirement, with where it is implemented and how it was verified.

> **Source of requirements:** the list given by the project owner in the project conversation (Lab 2 and Lab 3 "critical requirements"), plus the Lab 1 brief. The official lab documents are **not yet in this repository** (`docs/labs/`); items marked 📄 need their exact text.

Legend: ✅ implemented and verified · 🟡 implemented, not verified on a device or against the cloud · ❌ missing · 🔒 needs the project owner or team · 📄 needs the official text

"Verified" means automated tests or CI runs whose results are recorded in the PR. No item has been tested on a real device or against the real Firebase project yet.

## Lab 1
| Requirement | Status | Where / evidence |
|---|---|---|
| Android walking skeleton, at most 5 screens | 🟡 | PR #22. Navigation tests in `AppNavGraphTest` |
| At most 3 Firestore collections | ✅ | `users`, `rooms`, `bookings` (README → Firestore data) |
| Register, log in, log out, stay logged in | 🟡 | PR #26. `AuthValidatorTest`, `AuthViewModelTest`, navigation tests. Not tested against Firebase yet |
| GitHub: protected main, Issues, PRs, Projects board | ✅ | Repository settings, Issues #1–#31, PRs #21–#34 |
| Team of 3, at least 2 real PRs merged into main | 🔒 | #20, needs real teammates |

## Lab 2
| # | Requirement | Status | Where / evidence |
|---|---|---|---|
| 1 | Full CRUD for the main entity (booking) | 🟡 | PR #34. CRUD UI test `crud_create_read_update_delete_throughTheScreens` |
| 2 | One form for create and edit | 🟡 | PR #34. `RoomDetailScreen` (`?bookingId=` for edit). `edit_formStartsWithTheBookingsValues` |
| 3 | At least 3 validation rules incl. a cross-field rule | ✅ | PR #34. `BookingFormValidator`: 6 rules, 3 cross-field. `BookingFormValidatorTest` (14 tests) |
| 4 | Invalid input never reaches the backend | ✅ | PR #34. `create_invalidForm_neverReachesTheBackend` and 4 similar tests (0 repository writes). Rules re-check on the server |
| 5 | Delete with a confirmation dialog naming the item | 🟡 | PR #34. `deleteQuestion_namesTheBooking`. Check the expected wording 📄 |
| 6 | At least 3 extensions from E1–E9, each with its own Issue and PR | 🟡 | Chosen: E1, E3, E7 (see *Lab 2 extensions* below). E1 (Issue #36, PR #39) and E3 (Issue #37) implemented. E7 (#38) in progress |
| 7 | 8 server-side access-control scenarios verified | 🟡 📄 | `backend/tests/rules.test.js` (44 tests, see `docs/security-scenarios.md`). The mapping to the 8 official scenarios needs the document |
| 8 | Sprint 2 planning, retrospective, submission checklist | 🔒 | Templates in `docs/templates/`. Must be filled with the team's real sprint data |

### Lab 2 extensions
| Ext. | Acceptance criteria (official Lab 2 text) | Issue / PR | Status | Evidence |
|---|---|---|---|---|
| **E1 – Search** | Search at least two text fields; ignore letter case; clear-search button; filtering in pure Kotlin, not the UI | #36 / PR #39 | 🟡 | `ui/mybookings/BookingSearch.kt` searches **room name, purpose and date**, trims and lower-cases. Search field with ✕ "Clear search" button on My Bookings. `BookingSearchTest` (10), 3 tests in `MyBookingsViewModelTest`, UI test `myBookings_searchFiltersTheList_andClearShowsEverythingAgain`. Removing the case handling makes 8 tests fail. Not yet tried on a device |
| **E3 – Empty / no-results states** | Helpful message when the list is empty; a different message when a search finds nothing | #37 / PR *feature/37-empty-states* | 🟡 | Pure function `bookingListContent()` in `ui/mybookings/BookingListContent.kt` returns `Empty`, `NoResults(query)` or `Results`. Empty: *"You have no bookings yet"* + how to book. No results: *"No bookings match "…""* + search tips + **Show all bookings** button. `BookingListContentTest` (6), 3 ViewModel tests, 2 UI tests. Making no-results fall back to Empty makes 3 tests fail. Not yet tried on a device |
| **E7 – Statistics header** | At least two statistics from the user's bookings, calculated in pure Kotlin | #38 | ❌ | Not started |

## Lab 3
| # | Requirement | Status | Where / evidence |
|---|---|---|---|
| 1 | Reproducible backend with Firebase Emulator Suite | ✅ | PR #32. `firebase.json`, `npm run emulators`. `seed.test.js` |
| 2 | Backend config as code, seed data, 2 test users | ✅ | PR #32. `firebase.json`, `.firebaserc`, `firestore.rules`, `firestore.indexes.json`, `backend/seed-data.json` (2 users). `both test users can log in` |
| 3 | Debug → local emulators, release → cloud | 🟡 | PR #32. `FirebaseSetup.kt`, `BuildConfigTest`, generated BuildConfig and merged manifests checked. Not yet run on a device |
| 4 | Pending, Confirmed, Rejected statuses | ✅ | PR #33. `BookingStatus`, function integration tests |
| 5 | Conflict check on the server (Cloud Function) | ✅ | PR #33. `functions/src/index.js` `decideBooking`. `functions.test.js` in the Functions emulator |
| 6 | Simultaneous requests handled deterministically | ✅ | PR #33. Earliest `requestedAt`, then id, in one transaction per room. Unit tests 10–12, integration tests with 6 (batch) and 8 (parallel) requests |
| 7 | Every server decision logged | ✅ | PR #33. `logger.info('booking decision', …)`, `decisionReason`, `decidedAt`. Log excerpt in PR #33 |
| 8 | Client cannot set Confirmed or Rejected | ✅ | PR #33. Rules `status == 'Pending'`. Tests S9, S10 (proven to fail when the rule is weakened) |
| 9 | 3 additional security scenarios (11 total) | 🟡 📄 | S9–S11 in `rules.test.js`. Match them to the official scenarios |
| 10 | At least 12 Lab 3 unit tests, at least 15 total tests | ✅ | 17 function unit tests (`decision.test.js`) + 7 function integration tests. Total: 107 app + 44 rules/seed + 24 functions |
| 11 | Usability testing, retrospectives, final documentation | 🔒 | Templates in `docs/templates/`. Needs real participants and the team |

## Known gaps and decisions for the project owner
- **Cloud deployment of the function** needs the Firebase Blaze plan (README → Deploying).
- **Date picker:** 14 date chips instead of a calendar dialog. This can be changed if the lab expects a calendar picker.

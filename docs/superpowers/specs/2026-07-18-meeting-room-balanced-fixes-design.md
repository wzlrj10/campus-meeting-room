# Meeting Room Balanced Fixes Design

## Goal

Improve the reliability and usability of the existing meeting room booking system without changing its framework choices or adding new product modules.

The work covers all confirmed P1 functional defects and the highest-value P2 frontend defects. It preserves Spring Boot, MyBatis-Plus, MySQL, Vue 3, Vite, and Element Plus.

## Scope

- Prevent overlapping bookings and conflicting booking status transitions under concurrent requests.
- Enforce booking dates, opening hours, room availability, capacity, and valid transition rules consistently.
- Complete expired approved bookings automatically.
- Make dashboard data match its labels and role-specific navigation.
- Distinguish loading, error, empty, and success states in data-driven frontend sections.
- Make list filtering, pagination, room availability, and approval workflows reliable.
- Fix desktop overflow and mobile navigation, dialog, and drawer layouts.
- Add focused backend and frontend regression tests for the changed behavior.

## Non-Goals

- No security or authentication redesign in this change set.
- No new meeting room administration page.
- No attachment upload UI.
- No full operation-log page.
- No visual rebrand, component-library replacement, TypeScript migration, or global state-management library.
- No booking-slot table or large database redesign.

## Architecture

The backend remains a controller-service-mapper application. Small policy and transition boundaries will be introduced only where they remove duplicated business rules. Database row locks and conditional updates will provide correctness without requiring a schema migration. All production SQL will remain compatible with the documented MySQL 5.7 floor.

The frontend remains a route-based Vue application. Reusable request-state and latest-request helpers will be introduced as plain JavaScript composables/utilities, while each page continues to own its data and filters. A small navigation component will be shared by the desktop sidebar and mobile drawer.

## Backend Design

### Booking policy

Create a focused booking policy component backed by an injected `Clock`. It exposes one `LocalDateTime now()` snapshot so callers that need both a date and a time cannot cross midnight between two clock reads. It will define:

- Opening time: 08:00.
- Closing time: 21:00.
- Booking date/time must not be in the past.
- Start time must be before end time.
- The complete interval must remain inside opening hours.
- Attendee count must not exceed the current room capacity.
- Only rooms with `AVAILABLE` status may receive or approve bookings.

Creation and approval will both use the same policy so a room changed after submission cannot be approved with stale assumptions.

### Conflict serialization

Booking creation will run in one transaction with this order:

1. Validate the requested date and time.
2. Lock the target `meeting_room` row with `SELECT ... FOR UPDATE`.
3. Re-read and validate room status and capacity under the lock.
4. Count overlapping `PENDING` and `APPROVED` bookings.
5. Insert the new booking and initial status log.

Booking numbers will use a collision-resistant 32-character UUID-derived value so concurrent inserts across different rooms do not depend on millisecond timestamp uniqueness and still fit the existing `VARCHAR(32)` column.

Room status, capacity, and deletion operations will lock the same room row. They will reject changes that would invalidate future `PENDING` or `APPROVED` bookings. Using one lock target and one lock order avoids create-versus-maintenance races.

### Status transitions

Approval, rejection, cancellation, and automatic completion will use conditional updates that include the expected old status. A transition succeeds only when exactly one row is updated. User-driven transitions write a booking status history row only after that update succeeds. Approval runs at `READ_COMMITTED` isolation because it performs an immutable booking lookup before taking the room lock; the post-lock conflict query must see rows committed while that lock was being acquired.

Allowed transitions:

- `PENDING -> APPROVED`
- `PENDING -> REJECTED`
- `PENDING -> CANCELLED` by the applicant
- `APPROVED -> CANCELLED` by the applicant before the meeting starts
- `APPROVED -> COMPLETED` after the meeting ends

Approval will revalidate the room and booking policy while holding the relevant locks. Rejection requires a nonblank reason. Cancellation information will be recorded in the status history instead of overwriting the original approval remark.

### Completion processing

A scheduled service will run every 60 seconds, select expired `APPROVED` bookings, and transition them to `COMPLETED`. It will use the injected `Clock` and conditional transition method, making the behavior deterministic in tests and safe when multiple scheduler runs overlap. Because `booking_status_log.operator_id` is a nonnullable user foreign key and this scope forbids a schema migration, automatic completion will write an `operation_log` entry with a null operator instead of attributing the transition to a user who did not perform it.

### Dashboard and reports

The dashboard's "today schedule" query will return only currently effective approved bookings and order them by start time ascending. Students receive their own schedule; teachers and administrators receive the global schedule.

The overview "view all" destination will be role-aware: students go to personal bookings, managers go to the full booking records with today's date applied.

The report labeled "meeting room usage count" will count only `COMPLETED` bookings, so future approved reservations are not presented as historical usage.

## Frontend Design

### Request states

Introduce a reusable async-data composable with explicit `loading`, `error`, and `execute` state. Pages will render exactly one of four states:

- Loading: skeleton or loading overlay.
- Error: persistent message with a retry action.
- Empty: shown only after a successful request with no records.
- Success: data content.

The Axios interceptor will continue handling session expiration and error normalization, but page actions and page queries will own user-facing feedback. This prevents both silent business errors and duplicate network-error messages.

Reports and booking records will load independently. A chart failure must not prevent the booking table from loading.

### Lists and filters

Each search action will reset `current` to page 1 before loading. Pagination events will keep the selected page. The approval badge will use the server total rather than counting the current page.

The backend will expose a lightweight authenticated `GET /api/rooms/buildings` endpoint returning distinct nondeleted room buildings in ascending order. The building selector will use that endpoint instead of deriving options from the current room page.

### Room availability

Availability state will be stored per room as `loading`, `error`, or `data`. One room failure will not reject the entire page.

Every date change will advance a request generation number. Only responses from the latest generation may update the screen. The booking drawer will either keep the viewed availability date fixed or reload availability whenever its date changes; this implementation will reload the selected room so the displayed slots and submitted date always match.

### Approval workflow

The approval table will open a detail drawer containing applicant, department, topic, room, date/time, attendee count, purpose, contact phone, attachment link when present, current status, and existing approval information.

Approve and reject actions will live in the detail surface. Approval requires confirmation. Rejection requires a reason. After a successful action, the drawer and table will update from the server so stale status is not left on screen.

### Responsive behavior

- Replace the six fixed toolbar tracks with a container-aware wrapping grid.
- Ensure Element Plus inputs and date pickers use the available track width.
- Extract navigation content so desktop uses a sidebar and mobile uses a menu-triggered drawer.
- Constrain dialogs and booking drawers to the viewport with 16px side margins on narrow screens.
- Keep tables horizontally scrollable inside their own surfaces without creating page-level horizontal scrolling.
- Allow login submission with Enter and retain visible keyboard focus behavior.

The existing color tokens, typography, card radius, and reduced-motion rules remain unchanged.

## Error Handling

- Business validation errors are shown next to the relevant workflow and do not replace content with an empty state.
- Network errors produce a persistent retry state for page queries.
- Action errors keep the dialog or drawer open with the entered values intact.
- Stale transition failures reload the affected record and explain that another operation changed it.
- Availability failures are isolated to the affected room and can be retried.

## Testing Strategy

### Backend

Add tests before implementation for:

- Past dates and out-of-hours bookings are rejected.
- Room capacity and status are rechecked during approval.
- Conflict detection occurs after the room lock is acquired.
- A conditional transition that updates zero rows is reported as a stale operation.
- Only one competing approval/rejection or approval/cancellation transition succeeds.
- Expired approved bookings become completed and cannot then be cancelled.
- Dashboard schedules exclude invalid statuses and sort by start time ascending.
- Room maintenance and deletion reject future active bookings.

Tests will follow the existing JUnit 5 and Mockito stack. Add H2 as a test-only dependency in MySQL compatibility mode for focused mapper SQL, query, and conditional-update tests, keeping the development MySQL data untouched. H2 does not prove InnoDB locking semantics, so service tests will also assert the room-first lock order. Final runtime verification against the local MySQL instance will use read-only requests except for explicitly created test bookings that are cleaned up immediately.

### Frontend

Use Node's built-in test runner for extracted JavaScript helpers so no frontend test framework is added solely for this change. Template/CSS-only behavior uses reproducible browser assertions: capture the failing current behavior first, implement the change, then rerun the same assertion. Cover:

- Search resets pagination while page navigation does not.
- Async state separates errors from successful empty results.
- Older availability generations cannot overwrite newer results.
- Per-room availability failures do not reject successful room results.
- Role-aware overview destinations are correct.

Run the Vite production build and perform browser verification at desktop, laptop, tablet, and mobile viewport sizes. Verify login, room filtering, availability date changes, approval details, error/retry states, and absence of page-level horizontal overflow. Start live acceptance with automatic completion disabled so inspecting the seeded local MySQL data remains read-only.

## Success Criteria

- Concurrent requests cannot create overlapping active bookings for one room and interval.
- Competing status changes cannot both report success or create contradictory history.
- Past, out-of-hours, invalid-room, and over-capacity bookings are rejected at every relevant transition.
- Workbench schedules contain correct records in chronological order and link to the correct role-specific list.
- API failures never appear as genuine empty data.
- Filtering from any page returns results beginning at page 1.
- Availability always corresponds to the visible booking date and stale responses are ignored.
- Managers can inspect all collected booking details before deciding.
- No page-level horizontal overflow occurs at 1280px, 1024px, 768px, 390px, or 320px widths.
- Backend tests and frontend helper tests pass, and the frontend production build succeeds.

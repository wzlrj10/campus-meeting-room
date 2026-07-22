# Meeting Room Balanced Fixes Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Every behavior change follows a red-green-refactor cycle.

**Goal:** Make booking concurrency, lifecycle rules, dashboard data, frontend request states, approval workflows, and responsive layouts reliable without expanding the product into new administration modules.

**Architecture:** Keep the existing Spring Boot service/mapper and Vue route/page structure. Add one backend booking policy, explicit row-lock/conditional-update mapper methods, a small completion service, three focused frontend helpers, one async-state component, and one shared navigation component. No production schema migration is required.

**Tech Stack:** Java 17, Spring Boot 3.2.5, MyBatis-Plus 3.5.7, MySQL 5.7+, JUnit 5, Mockito, test-only H2, Vue 3, Vite 6, Element Plus, Node 24 built-in test runner.

## Global Constraints

- Preserve all behavior outside the approved design in `docs/superpowers/specs/2026-07-18-meeting-room-balanced-fixes-design.md`.
- Do not add a meeting-room administration page, upload UI, full log page, security redesign, TypeScript migration, or global frontend state library.
- Production SQL must remain compatible with MySQL 5.7; do not use CTEs, window functions, `SKIP LOCKED`, or MySQL 8-only syntax.
- All code and source text remain UTF-8; existing Chinese UI copy and visual tokens stay intact.
- User-driven transitions write `booking_status_log`; automatic completion writes `operation_log` with a null operator because the status-log schema requires a real user.
- H2 validates SQL shape and conditional updates, not InnoDB lock semantics. Service tests must assert room-first lock order.
- The workspace has no Git metadata. Replace commit steps with explicit checkpoints listing changed files and passing commands.

---

### Task 1: Introduce the testable booking time policy

**Files:**
- Modify: `backend/pom.xml`
- Create: `backend/src/main/java/com/shixun/meetingroom/config/TimeConfig.java`
- Create: `backend/src/main/java/com/shixun/meetingroom/service/BookingPolicy.java`
- Create: `backend/src/test/java/com/shixun/meetingroom/service/BookingPolicyTest.java`

**Interfaces:**
- Produces: `Clock applicationClock()` fixed to the Asia/Shanghai zone.
- Produces: `void validate(MeetingRoom room, LocalDate date, LocalTime start, LocalTime end, int attendeeCount)`, `void validateInterval(LocalDate date, LocalTime start, LocalTime end)`, `boolean hasStarted(RoomBooking booking)`, `boolean hasEnded(RoomBooking booking)`, `LocalDateTime now()`, `LocalDate today()`, `LocalTime nowTime()`, `OPEN_AT`, and `CLOSE_AT`.
- Consumed by: booking creation/approval/cancellation, room lifecycle checks, free-slot calculation, completion processing, and dashboard dates.

- [ ] **Step 1: Add H2 as a test-only dependency**

```xml
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>test</scope>
</dependency>
```

- [ ] **Step 2: Write the failing policy tests**

Use a fixed clock at `2026-07-18T10:00:00+08:00`. The test class must contain these behaviors:

```java
@Test void rejectsPastStart() {
    assertThrows(BusinessException.class,
            () -> policy.validate(availableRoom(20), LocalDate.of(2026, 7, 18),
                    LocalTime.of(9, 30), LocalTime.of(10, 30), 8));
}

@Test void rejectsBeforeOpeningTime() {
    assertThrows(BusinessException.class,
            () -> policy.validate(availableRoom(20), LocalDate.of(2026, 7, 19),
                    LocalTime.of(7, 30), LocalTime.of(9, 0), 8));
}

@Test void rejectsEndAfterClosingTime() {
    assertThrows(BusinessException.class,
            () -> policy.validate(availableRoom(20), LocalDate.of(2026, 7, 19),
                    LocalTime.of(20, 0), LocalTime.of(21, 30), 8));
}

@Test void allowsOpeningAndClosingBoundaries() {
    assertDoesNotThrow(() -> policy.validate(availableRoom(20), LocalDate.of(2026, 7, 19),
            LocalTime.of(8, 0), LocalTime.of(21, 0), 20));
}

@Test void rejectsUnavailableRoom() {
    MeetingRoom room = availableRoom(20);
    room.setStatus(RoomStatus.MAINTENANCE);
    assertThrows(BusinessException.class, () -> policy.validate(room, LocalDate.of(2026, 7, 19),
            LocalTime.of(10, 0), LocalTime.of(11, 0), 8));
}

@Test void rejectsAttendeesOverCapacity() {
    assertThrows(BusinessException.class, () -> policy.validate(availableRoom(6),
            LocalDate.of(2026, 7, 19), LocalTime.of(10, 0), LocalTime.of(11, 0), 7));
}
```

- [ ] **Step 3: Run the test and verify RED**

Run from `backend`:

```powershell
$env:JAVA_HOME='D:\Jerry\Java\JDK17'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn -Dtest=BookingPolicyTest test
```

Expected: compilation failure because `BookingPolicy` does not exist.

- [ ] **Step 4: Implement the policy and clock bean**

```java
@Configuration
public class TimeConfig {
    @Bean
    public Clock applicationClock() {
        return Clock.system(ZoneId.of("Asia/Shanghai"));
    }
}
```

```java
@Component
@RequiredArgsConstructor
public class BookingPolicy {
    public static final LocalTime OPEN_AT = LocalTime.of(8, 0);
    public static final LocalTime CLOSE_AT = LocalTime.of(21, 0);
    private final Clock clock;

    public void validate(MeetingRoom room, LocalDate date, LocalTime start,
                         LocalTime end, int attendeeCount) {
        validateInterval(date, start, end);
        if (room == null || Objects.equals(room.getDeleted(), 1)) {
            throw new BusinessException("会议室不存在");
        }
        if (!RoomStatus.AVAILABLE.equals(room.getStatus())) {
            throw new BusinessException("该会议室当前不可预约");
        }
        if (attendeeCount > room.getCapacity()) {
            throw new BusinessException("参会人数超过会议室容量");
        }
    }

    public void validateInterval(LocalDate date, LocalTime start, LocalTime end) {
        if (!start.isBefore(end)) throw new BusinessException("结束时间必须晚于开始时间");
        if (start.isBefore(OPEN_AT) || end.isAfter(CLOSE_AT)) {
            throw new BusinessException("预约时间必须在 08:00 至 21:00 之间");
        }
        if (LocalDateTime.of(date, start).isBefore(LocalDateTime.now(clock))) {
            throw new BusinessException("不能预约过去的时间");
        }
    }

    public boolean hasStarted(RoomBooking booking) {
        return !LocalDateTime.of(booking.getBookingDate(), booking.getStartTime())
                .isAfter(LocalDateTime.now(clock));
    }

    public boolean hasEnded(RoomBooking booking) {
        return !LocalDateTime.of(booking.getBookingDate(), booking.getEndTime())
                .isAfter(LocalDateTime.now(clock));
    }

    public LocalDateTime now() { return LocalDateTime.now(clock); }
    public LocalDate today() { return now().toLocalDate(); }
    public LocalTime nowTime() { return now().toLocalTime(); }
}
```

- [ ] **Step 5: Run tests and verify GREEN**

Run `mvn -Dtest=BookingPolicyTest test`. Expected: six tests pass.

- [ ] **Checkpoint:** Record `pom.xml`, `TimeConfig.java`, `BookingPolicy.java`, and `BookingPolicyTest.java`; keep the targeted test green.

---

### Task 2: Serialize booking conflicts and make transitions atomic

**Files:**
- Modify: `backend/src/main/java/com/shixun/meetingroom/mapper/MeetingRoomMapper.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/mapper/RoomBookingMapper.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/service/BookingService.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/service/impl/BookingServiceImpl.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/controller/AdminBookingController.java`
- Modify: `backend/src/test/java/com/shixun/meetingroom/service/BookingServiceImplTest.java`
- Create: `backend/src/test/resources/application-test.yml`
- Create: `backend/src/test/resources/schema-h2.sql`
- Create: `backend/src/test/java/com/shixun/meetingroom/mapper/RoomBookingMapperIntegrationTest.java`

**Interfaces:**
- Produces: `selectByIdForUpdate`, `countConflict(..., excludeBookingId)`, `updateApprovalStatusIfCurrent`, `updateStatusIfCurrent`, and manager booking detail lookup.
- Consumes: `BookingPolicy` from Task 1.
- Invariant: any flow needing both locks acquires `meeting_room` before `room_booking`.

- [ ] **Step 1: Extend the service test with failing lock/transition cases**

Add tests named:

```java
@Test void createBookingLocksRoomBeforeCheckingConflict() { /* Mockito InOrder */ }
@Test void approvalRechecksRoomStatusAndCapacityUnderLock() { /* locked room is MAINTENANCE */ }
@Test void rejectionRequiresReason() { /* REJECTED with blank remark */ }
@Test void zeroRowApprovalIsReportedAsStale() { /* conditional update returns 0; expect code 409 */ }
@Test void cancellationPreservesApprovalRemark() { /* verify pure status update, no entity overwrite */ }
@Test void approvedBookingCannotBeCancelledAfterStart() { /* fixed Clock boundary */ }
@Test void competingApprovalAndRejectionOnlyOneSucceeds() { /* stateful conditional-update stub */ }
@Test void successfulApprovalReturnsUpdatedStatusAndApprovalFields() { /* no stale PENDING VO */ }
@Test void generatedBookingNumbersFitSchemaAndDiffer() { /* two inserts, 32 ASCII chars, no collision */ }
```

Create the H2 MySQL-mode test profile and the minimal `sys_user`, `meeting_room`, `room_booking`, `booking_status_log`, and `operation_log` schema before adding mapper SQL. `RoomBookingMapperIntegrationTest` uses `@SpringBootTest`, `@ActiveProfiles("test")`, and `@Transactional`, and initially covers:

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:meeting_room_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=5000
    driver-class-name: org.h2.Driver
    username: sa
    password:
  sql:
    init:
      mode: always
      schema-locations: classpath:schema-h2.sql
app:
  booking:
    completion-enabled: false
    completion-interval-ms: 3600000
```

```text
bookingRowCanBeSelectedForUpdate
countConflictCanExcludeTheCurrentBooking
conditionalStatusUpdateChangesExactlyOneMatchingRow
conditionalStatusUpdateRejectsStaleStatus
```

For lock order use:

```java
InOrder order = inOrder(meetingRoomMapper, roomBookingMapper);
order.verify(meetingRoomMapper).selectByIdForUpdate(roomId);
order.verify(roomBookingMapper).countConflict(roomId, date, start, end, null);
```

- [ ] **Step 2: Run the targeted test and verify RED**

Run `mvn -Dtest=BookingServiceImplTest,RoomBookingMapperIntegrationTest test`.

Expected: compilation failures for the new mapper signatures and failing stale/lock assertions.

- [ ] **Step 3: Add explicit mapper SQL**

```java
@Select("SELECT * FROM meeting_room WHERE id = #{id} AND deleted = 0 FOR UPDATE")
MeetingRoom selectByIdForUpdate(@Param("id") Long id);
```

```java
@Select("SELECT * FROM room_booking WHERE id = #{id} AND deleted = 0 FOR UPDATE")
RoomBooking selectByIdForUpdate(@Param("id") Long id);

int countConflict(@Param("roomId") Long roomId,
                  @Param("bookingDate") LocalDate bookingDate,
                  @Param("startTime") LocalTime startTime,
                  @Param("endTime") LocalTime endTime,
                  @Param("excludeBookingId") Long excludeBookingId);

@Update("""
        UPDATE room_booking
        SET status = #{newStatus}, approver_id = #{approverId},
            approve_time = #{approveTime}, approve_remark = #{remark},
            update_time = CURRENT_TIMESTAMP
        WHERE id = #{id} AND status = #{expectedStatus} AND deleted = 0
        """)
int updateApprovalStatusIfCurrent(@Param("id") Long id,
                                  @Param("expectedStatus") String expectedStatus,
                                  @Param("newStatus") String newStatus,
                                  @Param("approverId") Long approverId,
                                  @Param("approveTime") LocalDateTime approveTime,
                                  @Param("remark") String remark);

@Update("""
        UPDATE room_booking
        SET status = #{newStatus}, update_time = CURRENT_TIMESTAMP
        WHERE id = #{id} AND status = #{expectedStatus} AND deleted = 0
        """)
int updateStatusIfCurrent(@Param("id") Long id,
                          @Param("expectedStatus") String expectedStatus,
                          @Param("newStatus") String newStatus);
```

Update conflict SQL with:

```sql
AND (#{excludeBookingId} IS NULL OR id <> #{excludeBookingId})
```

- [ ] **Step 4: Refactor booking creation and transitions**

Creation order must be exactly:

```java
bookingPolicy.validateInterval(request.getBookingDate(), request.getStartTime(), request.getEndTime());
MeetingRoom room = meetingRoomMapper.selectByIdForUpdate(request.getRoomId());
bookingPolicy.validate(room, request.getBookingDate(), request.getStartTime(),
        request.getEndTime(), request.getAttendeeCount());
int conflicts = roomBookingMapper.countConflict(room.getId(), request.getBookingDate(),
        request.getStartTime(), request.getEndTime(), null);
```

Approval/rejection order must be ordinary booking read for immutable `roomId`, room lock, booking lock, validation, conditional update, then log. Run `updateStatus` with `@Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)` so a post-lock conflict query sees rows committed while the room lock was being acquired. For approval, re-run the booking policy and conflict check excluding the booking itself. When a conditional update returns zero:

```java
throw new BusinessException(409, "预约状态已被其他操作更新，请刷新后重试");
```

Reject blank reasons in the service. Cancellation locks room then booking, validates ownership/status/start boundary, runs `updateStatusIfCurrent`, and never writes `approveRemark`. After a successful conditional approval update, update the locked in-memory booking with the new status, approver, approval time, and remark before mapping the response.

Add `BookingService.getBooking(Long bookingId)` and `GET /api/admin/bookings/{id}` so the approval drawer can reload one record after a stale transition even when it no longer matches the pending-list filter.

Replace the millisecond booking number with a 32-character value compatible with `VARCHAR(32)`:

```java
return "BK" + UUID.randomUUID().toString().replace("-", "").substring(0, 30).toUpperCase();
```

- [ ] **Step 5: Run targeted and full backend tests**

Run:

```powershell
mvn -Dtest=BookingPolicyTest,BookingServiceImplTest test
mvn test
```

Expected: all tests pass and no stale transition writes a status log.

- [ ] **Checkpoint:** Record mapper/service/DTO/test changes and the passing test counts.

---

### Task 3: Protect room lifecycle changes and expose stable buildings

**Files:**
- Modify: `backend/src/main/java/com/shixun/meetingroom/mapper/RoomBookingMapper.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/mapper/MeetingRoomMapper.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/service/MeetingRoomService.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/service/impl/MeetingRoomServiceImpl.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/controller/MeetingRoomController.java`
- Create: `backend/src/test/java/com/shixun/meetingroom/service/MeetingRoomServiceImplTest.java`
- Create: `backend/src/test/java/com/shixun/meetingroom/mapper/MeetingRoomMapperIntegrationTest.java`
- Modify: `backend/src/test/java/com/shixun/meetingroom/mapper/RoomBookingMapperIntegrationTest.java`

**Interfaces:**
- Produces: `List<String> listBuildings()` and `GET /api/rooms/buildings`.
- Produces: `countFutureActive` and `countFutureActiveOverCapacity`.
- Consumes: room lock and one `BookingPolicy.now()` snapshot; `availability(null)` uses `BookingPolicy.today()`.

Mapper signatures are:

```java
int countFutureActive(@Param("roomId") Long roomId,
                      @Param("today") LocalDate today,
                      @Param("now") LocalTime now);
int countFutureActiveOverCapacity(@Param("roomId") Long roomId,
                                  @Param("capacity") Integer capacity,
                                  @Param("today") LocalDate today,
                                  @Param("now") LocalTime now);
```

- [ ] **Step 1: Write failing lifecycle tests**

Add tests:

```text
rejectsMaintenanceWhenFutureActiveBookingExists
rejectsCapacityReductionBelowFutureAttendees
allowsMetadataOnlyUpdate
deleteRejectsFutureActiveBooking
listBuildingsReturnsMapperValues
roomRowCanBeSelectedForUpdate
selectBuildingsReturnsDistinctSortedValues
futureActiveCountsOnlyPendingAndApprovedAfterTheSnapshot
futureActiveOverCapacityUsesStrictCapacityThreshold
```

Each update/delete test verifies `selectByIdForUpdate(id)` occurs before booking counts.

- [ ] **Step 2: Run and verify RED**

Run `mvn -Dtest=MeetingRoomServiceImplTest,*MapperIntegrationTest test`.

Expected: compilation failure for lifecycle mapper methods and `listBuildings`.

- [ ] **Step 3: Add future-active and buildings SQL**

Both future-active queries use:

```sql
status IN ('PENDING', 'APPROVED')
AND deleted = 0
AND (booking_date > #{today}
     OR (booking_date = #{today} AND end_time > #{now}))
```

The over-capacity query additionally uses `attendee_count > #{capacity}`.

Buildings SQL:

```java
@Select("""
        SELECT DISTINCT building FROM meeting_room
        WHERE deleted = 0 AND building IS NOT NULL AND TRIM(building) <> ''
        ORDER BY building
        """)
List<String> selectBuildings();
```

- [ ] **Step 4: Implement lifecycle checks under the room lock**

- Reject status changes away from `AVAILABLE` when future active bookings exist.
- Reject capacity reductions only when a future active booking exceeds the new capacity.
- Reject deletion when future active bookings exist.
- Allow name/location/description/manager updates that do not invalidate bookings.
- Replace hardcoded free-slot boundaries with `BookingPolicy.OPEN_AT` and `CLOSE_AT`.
- Add controller method `@GetMapping("/buildings")` returning `meetingRoomService.listBuildings()`.

- [ ] **Step 5: Verify GREEN**

Run `mvn -Dtest=MeetingRoomServiceImplTest test`, then `mvn test`.

- [ ] **Checkpoint:** Record lifecycle mapper/service/controller/test changes and passing output.

---

### Task 4: Complete expired bookings and correct dashboard/report semantics

**Files:**
- Modify: `backend/src/main/java/com/shixun/meetingroom/MeetingRoomApplication.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/mapper/RoomBookingMapper.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/service/BookingService.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/service/impl/BookingServiceImpl.java`
- Modify: `backend/src/main/java/com/shixun/meetingroom/service/impl/DashboardServiceImpl.java`
- Create: `backend/src/main/java/com/shixun/meetingroom/service/BookingCompletionService.java`
- Create: `backend/src/main/java/com/shixun/meetingroom/scheduler/BookingCompletionScheduler.java`
- Create: `backend/src/test/java/com/shixun/meetingroom/service/BookingCompletionServiceTest.java`
- Create: `backend/src/test/java/com/shixun/meetingroom/service/DashboardServiceImplTest.java`
- Modify: `backend/src/test/java/com/shixun/meetingroom/service/BookingServiceImplTest.java`
- Modify: `backend/src/test/java/com/shixun/meetingroom/mapper/RoomBookingMapperIntegrationTest.java`

**Interfaces:**
- Produces: `int completeExpiredBookings(int limit)` and a 60-second scheduler.
- Produces mapper methods `List<RoomBooking> selectExpiredApproved(LocalDate today, LocalTime now, int limit)` and `List<RoomBooking> selectTodaySchedule(LocalDate date, Long applicantId)`.
- Produces service method `List<BookingVO> listTodaySchedule(LocalDate date, Long applicantId)`.
- Consumes: conditional status update, `OperationLogMapper`, `BookingPolicy`, and existing `toBookingVO` mapping.

Mapper signatures are:

```java
List<RoomBooking> selectExpiredApproved(@Param("today") LocalDate today,
                                        @Param("now") LocalTime now,
                                        @Param("limit") int limit);
List<RoomBooking> selectTodaySchedule(@Param("date") LocalDate date,
                                      @Param("applicantId") Long applicantId);
```

- [ ] **Step 1: Write failing completion/dashboard tests**

Required tests:

```text
completesApprovedBookingAtEndTime
doesNotCompletePendingOrFutureBooking
zeroRowCompletionDoesNotWriteOperationLog
completedBookingCannotBeCancelled
todayScheduleContainsOnlyApprovedBookingsInAscendingOrder
studentDashboardLimitsScheduleToApplicant
reportUsageCountsCompletedBookingsOnly
expiredSelectionIncludesOnlyApprovedAtTheEndBoundaryAndHonorsLimitOrder
todayScheduleQuerySortsByStartTimeAscending
```

- [ ] **Step 2: Run and verify RED**

Run `mvn -Dtest=BookingCompletionServiceTest,DashboardServiceImplTest,BookingServiceImplTest,RoomBookingMapperIntegrationTest test`.

Expected: missing completion service/schedule API and failing report status assertion.

- [ ] **Step 3: Add expired and schedule queries**

Expired selection:

```sql
SELECT * FROM room_booking
WHERE deleted = 0 AND status = 'APPROVED'
  AND (booking_date < #{today}
       OR (booking_date = #{today} AND end_time <= #{now}))
ORDER BY booking_date, start_time, id
LIMIT #{limit}
```

Today's schedule selects `APPROVED`, matches the date, conditionally matches applicant, and orders `start_time ASC, id ASC`.

- [ ] **Step 4: Implement completion service and scheduler**

`BookingCompletionService.completeExpiredBookings` is public and `@Transactional`. Read `LocalDateTime now = bookingPolicy.now()` once and pass its date/time components to the expired query. For each selected row, run `updateStatusIfCurrent(id, APPROVED, COMPLETED)`. Only successful rows insert:

```java
OperationLogEntity log = new OperationLogEntity();
log.setModuleName("预约管理");
log.setActionName("系统自动完成预约");
log.setTargetType("RoomBooking");
log.setTargetId(booking.getId());
log.setResultStatus("SUCCESS");
operationLogMapper.insert(log);
```

The scheduler is a separate bean, uses `@ConditionalOnProperty(name = "app.booking.completion-enabled", havingValue = "true", matchIfMissing = true)` and `@Scheduled(fixedDelayString = "${app.booking.completion-interval-ms:60000}")`, and calls `completeExpiredBookings(100)`. Add `@EnableScheduling` to the application. The test profile disables this bean so integration-test data cannot be changed in the background.

- [ ] **Step 5: Correct dashboard and reports**

- Inject `Clock`/`BookingPolicy` into `DashboardServiceImpl`.
- Replace the current paginated today lookup with `listTodaySchedule`.
- Limit students by applicant ID; managers receive global records.
- Count `COMPLETED` rather than `APPROVED` in room usage.
- Preserve the existing status-distribution series.

- [ ] **Step 6: Verify GREEN**

Run the targeted tests and `mvn test`.

- [ ] **Checkpoint:** Record scheduler, service, dashboard, mapper, and test changes.

---

### Task 5: Add frontend helper tests

**Files:**
- Modify: `frontend/package.json`
- Create: `frontend/src/composables/useRequestState.js`
- Create: `frontend/src/utils/pagedQuery.js`
- Create: `frontend/src/utils/availability.js`
- Create: `frontend/src/utils/overviewNavigation.js`
- Create: `frontend/test/request-state.test.js`
- Create: `frontend/test/paged-query.test.js`
- Create: `frontend/test/availability.test.js`
- Create: `frontend/test/overview-navigation.test.js`

**Interfaces:**
- Frontend produces `useRequestState`, `createPagedQuery`, `createAvailabilityLoader`, and `getOverviewBookingsRoute`.

- [ ] **Step 1: Add Node test script and failing frontend tests**

Add:

```json
"test": "node --test"
```

Required tests:

```text
execute distinguishes a rejected request from a successful empty result
search resets current before loading
page preserves the selected current page
size resets current before loading
older generation cannot commit after a newer generation begins
one room failure does not discard successful room availability
students open personal bookings
teachers and system administrators open dated reports
```

Run `npm test`. Expected: module-not-found failures for the helpers.

- [ ] **Step 2: Implement the frontend helpers**

`useRequestState()` returns:

```js
{ loading, error, succeeded, execute }
```

`execute(loader)` clears prior state, returns `{ ok: true, data }` or `{ ok: false, error }`, and sets `succeeded` only on success.

`createPagedQuery(filters, load)` returns `search`, `page`, and `size`; `search` and `size` set `filters.current = 1`, while `page` preserves it.

`createAvailabilityLoader(fetchAvailability)` returns `{ states, load, retry }`. `states` is a reactive room-ID map. `load(rooms, date)` increments a global generation, synchronously seeds every room with `{ loading: true, error: null, data: null, date }`, then settles each request independently and commits that room immediately only when both its generation and per-room request version are still current. `retry(room, date)` increments only that room's request version, preserving other in-flight room requests. Both methods return promises so tests can await completion; pages may intentionally fire `load` without awaiting it after the room list has rendered.

`getOverviewBookingsRoute(roleCode, bookingDate)` returns `{ name: 'bookings' }` for students/unknown roles and `{ name: 'reports', query: { bookingDate } }` for teachers/admins.

- [ ] **Step 3: Verify all helper and backend tests**

Run `npm test` and `mvn test`.

- [ ] **Checkpoint:** Record test resources, mapper tests, frontend helpers/tests, and exact pass counts.

---

### Task 6: Apply explicit request states and correct page workflows

**Files:**
- Create: `frontend/src/components/AsyncDataState.vue`
- Modify: `frontend/src/services/api.js`
- Modify: `frontend/src/views/OverviewView.vue`
- Modify: `frontend/src/views/RoomsView.vue`
- Modify: `frontend/src/views/BookingsView.vue`
- Modify: `frontend/src/views/ApprovalsView.vue`
- Modify: `frontend/src/views/ReportsView.vue`
- Modify: `frontend/src/views/AccountView.vue`
- Modify: `frontend/src/views/LoginView.vue`

**Interfaces:**
- Consumes all Task 5 helpers and `GET /api/rooms/buildings`.
- Consumes `GET /api/admin/bookings/{id}` when an approval action reports a stale transition.
- Produces visible loading/error/empty/success states and role-correct navigation.

- [ ] **Step 0: Record failing browser assertions before UI edits**

With the unchanged frontend running against the backend with completion disabled, record that a forced list-query failure is not rendered as a persistent retry state, a forced report failure prevents booking records, and Enter on the login form does not submit. These are the RED observations for template wiring that has no added component-test framework.

- [ ] **Step 1: Create the async data state component**

Props: `loading`, `error`, `empty`, `emptyDescription`, `loadingRows`; emit `retry`. Render mutually exclusive skeleton/loading, persistent `el-result` with retry, `el-empty`, or default slot.

- [ ] **Step 2: Make Axios normalize errors without showing toasts**

Remove `ElMessage` from `api.js`. Preserve 401 session clearing/redirect. Normalize both business and HTTP failures into `Error` objects carrying `code` and `status`. Every page action owns exactly one success/error toast; query errors are rendered by `AsyncDataState`.

Add:

```js
buildings() {
  return http.get('/rooms/buildings')
}
```

- [ ] **Step 3: Convert overview and list pages to four states**

- Use `useRequestState().execute` around every page query.
- Render empty only when `succeeded && records.length === 0`.
- Use `createPagedQuery` for search/page/size handlers.
- Pass `{ ...filters }` snapshots to APIs.
- Load report charts and booking records independently on mount.
- Initialize `ReportsView.bookingDate` from `useRoute().query.bookingDate`.
- Use `getOverviewBookingsRoute` for the overview button.
- Add `COMPLETED` to booking/report status filters.
- Update the report status helper copy so it lists the completed state as well.
- Fetch pending total independently with `adminPage({ status: 'PENDING', current: 1, size: 1 })`.

- [ ] **Step 4: Fix room building and availability behavior**

- Replace current-page computed buildings with `roomApi.buildings()`.
- Do not await all availability before ending room-list loading.
- Store card availability as `{ loading, error, data, date }` and support per-room retry.
- Give the booking drawer its own availability loader/state.
- Watch `bookingForm.bookingDate` and reload the selected room; stale responses cannot commit.
- Disable past dates and validate start/end order before submission.

- [ ] **Step 5: Build the approval detail workflow**

Replace direct approve/reject table buttons with “查看详情”. Add a responsive drawer showing every existing `BookingVO` decision field. Approval uses `ElMessageBox.confirm`; rejection uses a required trimmed reason. Action errors keep the drawer open; stale code 409 reloads the drawer record through `GET /api/admin/bookings/{id}`, reloads the list, and explains that another operation changed it. Success refreshes table and pending total.

- [ ] **Step 6: Complete action error handling**

Add `try/catch` around cancel, approve, reject, password update/reset, registration, login, and booking submission. Treat MessageBox cancellation as a neutral exit. Do not emit both interceptor and page toasts.

- [ ] **Step 7: Verify frontend helpers and build**

Run:

```powershell
npm test
npm run build
```

Expected: tests pass and Vite production build succeeds.

- [ ] **Checkpoint:** Record component/API/view changes and passing test/build output.

---

### Task 7: Make navigation and layouts responsive

**Files:**
- Create: `frontend/src/components/AppNavigation.vue`
- Modify: `frontend/src/layouts/MainLayout.vue`
- Modify: `frontend/src/views/LoginView.vue`
- Modify: `frontend/src/views/RoomsView.vue`
- Modify: `frontend/src/views/AccountView.vue`
- Modify: `frontend/src/views/ApprovalsView.vue`
- Modify: `frontend/src/styles/main.css`

**Interfaces:**
- `AppNavigation` accepts `manager: Boolean` and emits `navigate`.
- Desktop renders it in `el-aside`; mobile renders the same component in a left-side `el-drawer`.

- [ ] **Step 0: Record failing responsive assertions**

Before layout edits, run the width assertion at 768px, 390px, and 320px and capture the existing sidebar/dialog/toolbar failures. Reuse the same viewport assertions after implementation as the GREEN check.

- [ ] **Step 1: Extract shared navigation and add mobile drawer**

Move the existing menu into `AppNavigation.vue`. Add an icon-only Menu button with tooltip and `aria-label="打开导航"`; show it only at the mobile breakpoint. Close the drawer after route selection. Do not duplicate menu definitions.

- [ ] **Step 2: Replace fixed toolbar tracks**

Use:

```css
.toolbar-panel,
.user-toolbar {
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 170px), 1fr));
}

.toolbar-panel .el-input,
.toolbar-panel .el-select,
.toolbar-panel .el-input-number,
.toolbar-panel .el-date-editor,
.user-toolbar .el-input,
.user-toolbar .el-select,
.user-toolbar .el-date-editor {
  width: 100%;
  min-width: 0;
}
```

Ensure main columns, surfaces, and table containers have `min-width: 0`; pagination may scroll inside its row but may not widen the page.

- [ ] **Step 3: Constrain dialogs and drawers**

Apply shared responsive classes so login registration, account password, booking, approval, and mobile navigation surfaces never exceed `calc(100vw - 32px)` on narrow screens. Preserve 520px/460px/420px desktop maximums.

- [ ] **Step 4: Fix keyboard submission and focus**

Change login form to:

```vue
<el-form ... @submit.prevent="handleLogin">
  ...
  <el-button native-type="submit" ...>登录工作台</el-button>
</el-form>
```

Retain visible `:focus-visible` outlines for custom account buttons and the mobile navigation button.

- [ ] **Step 5: Verify tests/build**

Run `npm test` and `npm run build`.

- [ ] **Checkpoint:** Record navigation/layout/view/CSS changes and build output.

---

### Task 8: Run complete verification and live browser acceptance

**Files:**
- Update only if verification finds a regression in files already listed above.
- Do not modify generated reports or unrelated project files.

- [ ] **Step 1: Run fresh automated verification**

Backend:

```powershell
$env:JAVA_HOME='D:\Jerry\Java\JDK17'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn clean test
```

Frontend:

```powershell
npm test
npm run build
```

Record exact test counts, failures, and bundle warnings.

- [ ] **Step 2: Start backend and frontend temporarily**

Start Spring Boot on 8080 with `--app.booking.completion-enabled=false` and Vite on 5173. Confirm `/api/rooms` returns data with a test login before treating any empty UI as a frontend problem. The disabled scheduler keeps acceptance read-only against seeded MySQL data.

- [ ] **Step 3: Verify functional workflows**

- Login with Enter.
- Search after navigating beyond page 1 and confirm current resets to 1.
- Rapidly switch availability dates and confirm only the newest date appears.
- Simulate one availability failure and confirm other rooms retain results.
- Inspect approval details; open and dismiss the approval confirmation, and verify a trimmed rejection reason is required without submitting a mutation against seeded data.
- Confirm manager “查看全部” opens dated full records.
- Confirm chart failure does not prevent booking-record loading.
- Force one list query to fail, verify the persistent retry state is not an empty state, restore the request, click retry, and verify data returns.
- Force the report summary to fail while booking records succeed, then restore it and verify its retry independently recovers the chart.

- [ ] **Step 4: Verify responsive viewports**

Use 1280x720, 1024x768, 768x1024, 390x844, and 320x568. For every route verify:

```js
document.documentElement.scrollWidth === document.documentElement.clientWidth
```

Also verify mobile navigation, dialog side margins, drawer width, table-local scrolling, non-overlapping text, and visible focus.

- [ ] **Step 5: Stop temporary services and report residual risks**

Stop every process started for acceptance. Keep live checks read-only; if a uniquely identified test booking is explicitly created, record its IDs and remove its status/operation logs and booking row before finishing. Report that application-level locks do not protect direct out-of-band database writes and that H2 cannot prove InnoDB semantics. Confirm no source changes remain unverified.

- [ ] **Final checkpoint:** Summarize changed files, automated evidence, browser evidence, and any remaining limitation.

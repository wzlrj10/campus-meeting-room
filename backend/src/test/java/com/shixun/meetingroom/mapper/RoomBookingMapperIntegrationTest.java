package com.shixun.meetingroom.mapper;

import com.shixun.meetingroom.constant.BookingStatus;
import com.shixun.meetingroom.entity.RoomBooking;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RoomBookingMapperIntegrationTest {

    private static final long APPLICANT_ID = 101L;
    private static final long OTHER_APPLICANT_ID = 103L;
    private static final long APPROVER_ID = 102L;
    private static final long ROOM_ID = 201L;
    private static final long BOOKING_ID = 301L;
    private static final LocalDate BOOKING_DATE = LocalDate.of(2026, 7, 20);
    private static final LocalTime START_TIME = LocalTime.of(10, 0);
    private static final LocalTime END_TIME = LocalTime.of(11, 0);

    @Autowired
    private RoomBookingMapper roomBookingMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void seedReferences() {
        insertUser(APPLICANT_ID, "applicant");
        insertUser(OTHER_APPLICANT_ID, "other-applicant");
        insertUser(APPROVER_ID, "approver");
        jdbcTemplate.update("""
                INSERT INTO meeting_room
                    (id, room_name, building, floor_no, capacity, manager_id, status, deleted)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, ROOM_ID, "Test Room", "Test Building", 2, 20, APPROVER_ID, "AVAILABLE", 0);
    }

    @Test
    void bookingRowCanBeSelectedForUpdate() {
        insertBooking(BookingStatus.PENDING);

        RoomBooking locked = roomBookingMapper.selectByIdForUpdate(BOOKING_ID);

        assertThat(locked).isNotNull();
        assertThat(locked.getId()).isEqualTo(BOOKING_ID);
        assertThat(locked.getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void countConflictCanExcludeTheCurrentBooking() {
        insertBooking(BookingStatus.APPROVED);

        int includingCurrent = roomBookingMapper.countConflict(
                ROOM_ID, BOOKING_DATE, LocalTime.of(10, 30), LocalTime.of(11, 30), null);
        int excludingCurrent = roomBookingMapper.countConflict(
                ROOM_ID, BOOKING_DATE, LocalTime.of(10, 30), LocalTime.of(11, 30), BOOKING_ID);

        assertThat(includingCurrent).isEqualTo(1);
        assertThat(excludingCurrent).isZero();
    }

    @Test
    void conditionalStatusUpdateChangesExactlyOneMatchingRow() {
        insertBooking(BookingStatus.PENDING);
        LocalDateTime approvedAt = LocalDateTime.of(2026, 7, 18, 10, 15);

        int changed = roomBookingMapper.updateApprovalStatusIfCurrent(
                BOOKING_ID,
                BookingStatus.PENDING,
                BookingStatus.APPROVED,
                APPROVER_ID,
                approvedAt,
                "Approved for use"
        );

        assertThat(changed).isEqualTo(1);
        RoomBooking updated = roomBookingMapper.selectById(BOOKING_ID);
        assertThat(updated.getStatus()).isEqualTo(BookingStatus.APPROVED);
        assertThat(updated.getApproverId()).isEqualTo(APPROVER_ID);
        assertThat(updated.getApproveTime()).isEqualTo(approvedAt);
        assertThat(updated.getApproveRemark()).isEqualTo("Approved for use");
    }

    @Test
    void conditionalStatusUpdateRejectsStaleStatus() {
        insertBooking(BookingStatus.APPROVED);

        int changed = roomBookingMapper.updateStatusIfCurrent(
                BOOKING_ID, BookingStatus.PENDING, BookingStatus.CANCELLED);

        assertThat(changed).isZero();
        assertThat(roomBookingMapper.selectById(BOOKING_ID).getStatus())
                .isEqualTo(BookingStatus.APPROVED);
    }

    @Test
    void futureActiveCountsOnlyPendingAndApprovedAfterTheSnapshot() {
        LocalDate snapshotDate = LocalDate.of(2026, 7, 20);
        LocalTime snapshotTime = LocalTime.of(10, 0);

        insertBooking(310L, BookingStatus.PENDING, snapshotDate,
                LocalTime.of(9, 0), LocalTime.of(10, 1), 8, 0);
        insertBooking(311L, BookingStatus.APPROVED, snapshotDate.plusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(312L, BookingStatus.REJECTED, snapshotDate.plusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(313L, BookingStatus.CANCELLED, snapshotDate.plusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 8, 0);
        insertBooking(314L, BookingStatus.COMPLETED, snapshotDate.plusDays(1),
                LocalTime.of(10, 0), LocalTime.of(11, 0), 8, 0);
        insertBooking(315L, BookingStatus.PENDING, snapshotDate,
                LocalTime.of(9, 0), snapshotTime, 8, 0);
        insertBooking(316L, BookingStatus.APPROVED, snapshotDate.minusDays(1),
                LocalTime.of(11, 0), LocalTime.of(12, 0), 8, 0);
        insertBooking(317L, BookingStatus.APPROVED, snapshotDate.plusDays(1),
                LocalTime.of(11, 0), LocalTime.of(12, 0), 8, 1);

        int count = roomBookingMapper.countFutureActive(ROOM_ID, snapshotDate, snapshotTime);

        assertThat(count).isEqualTo(2);
    }

    @Test
    void futureActiveOverCapacityUsesStrictCapacityThreshold() {
        LocalDate snapshotDate = LocalDate.of(2026, 7, 20);
        LocalTime snapshotTime = LocalTime.of(10, 0);

        insertBooking(320L, BookingStatus.PENDING, snapshotDate.plusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 9, 0);
        insertBooking(321L, BookingStatus.APPROVED, snapshotDate.plusDays(1),
                LocalTime.of(10, 0), LocalTime.of(11, 0), 8, 0);
        insertBooking(322L, BookingStatus.PENDING, snapshotDate.plusDays(1),
                LocalTime.of(11, 0), LocalTime.of(12, 0), 7, 0);

        int count = roomBookingMapper.countFutureActiveOverCapacity(
                ROOM_ID, 8, snapshotDate, snapshotTime);

        assertThat(count).isEqualTo(1);
    }

    @Test
    void expiredSelectionIncludesOnlyApprovedAtTheEndBoundaryAndHonorsLimitOrder() {
        LocalDate today = LocalDate.of(2026, 7, 20);
        LocalTime now = LocalTime.of(10, 0);

        insertBooking(330L, BookingStatus.APPROVED, today.minusDays(1),
                LocalTime.of(10, 0), LocalTime.of(11, 0), 8, 0);
        insertBooking(331L, BookingStatus.APPROVED, today.minusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0), 8, 0);
        insertBooking(332L, BookingStatus.APPROVED, today.minusDays(1),
                LocalTime.of(9, 0), LocalTime.of(9, 30), 8, 0);
        insertBooking(333L, BookingStatus.APPROVED, today,
                LocalTime.of(8, 0), now, 8, 0);
        insertBooking(334L, BookingStatus.APPROVED, today,
                LocalTime.of(8, 30), LocalTime.of(9, 30), 8, 0);

        insertBooking(340L, BookingStatus.PENDING, today.minusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(341L, BookingStatus.REJECTED, today.minusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(342L, BookingStatus.CANCELLED, today.minusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(343L, BookingStatus.COMPLETED, today.minusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(344L, BookingStatus.APPROVED, today,
                LocalTime.of(9, 30), LocalTime.of(10, 1), 8, 0);
        insertBooking(345L, BookingStatus.APPROVED, today.plusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(346L, BookingStatus.APPROVED, today.minusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 1);

        var expired = roomBookingMapper.selectExpiredApproved(today, now, 4);

        assertThat(expired)
                .extracting(RoomBooking::getId)
                .containsExactly(331L, 332L, 330L, 333L);
    }

    @Test
    void todayScheduleQuerySortsByStartTimeAscending() {
        LocalDate date = LocalDate.of(2026, 7, 20);

        insertBooking(360L, APPLICANT_ID, BookingStatus.APPROVED, date,
                LocalTime.of(11, 0), LocalTime.of(12, 0), 8, 0);
        insertBooking(361L, OTHER_APPLICANT_ID, BookingStatus.APPROVED, date,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 8, 0);
        insertBooking(362L, APPLICANT_ID, BookingStatus.APPROVED, date,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 8, 0);
        insertBooking(363L, APPLICANT_ID, BookingStatus.APPROVED, date,
                LocalTime.of(9, 0), LocalTime.of(10, 0), 8, 0);
        insertBooking(364L, APPLICANT_ID, BookingStatus.PENDING, date,
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(365L, APPLICANT_ID, BookingStatus.COMPLETED, date,
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(366L, APPLICANT_ID, BookingStatus.APPROVED, date.plusDays(1),
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 0);
        insertBooking(367L, APPLICANT_ID, BookingStatus.APPROVED, date,
                LocalTime.of(8, 0), LocalTime.of(9, 0), 8, 1);

        var globalSchedule = roomBookingMapper.selectTodaySchedule(date, null);
        var applicantSchedule = roomBookingMapper.selectTodaySchedule(date, APPLICANT_ID);

        assertThat(globalSchedule)
                .extracting(RoomBooking::getId)
                .containsExactly(361L, 362L, 363L, 360L);
        assertThat(applicantSchedule)
                .extracting(RoomBooking::getId)
                .containsExactly(362L, 363L, 360L);
    }

    private void insertUser(long id, String username) {
        jdbcTemplate.update("""
                INSERT INTO sys_user
                    (id, username, password_hash, real_name, role_id, department, status, deleted)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, username, "test-hash", username, 1L, "Test Department", 1, 0);
    }

    private void insertBooking(String status) {
        insertBooking(BOOKING_ID, status, BOOKING_DATE, START_TIME, END_TIME, 8, 0);
    }

    private void insertBooking(long id,
                               String status,
                               LocalDate bookingDate,
                               LocalTime startTime,
                               LocalTime endTime,
                               int attendeeCount,
                               int deleted) {
        insertBooking(id, APPLICANT_ID, status, bookingDate, startTime, endTime, attendeeCount, deleted);
    }

    private void insertBooking(long id,
                               long applicantId,
                               String status,
                               LocalDate bookingDate,
                               LocalTime startTime,
                               LocalTime endTime,
                               int attendeeCount,
                               int deleted) {
        jdbcTemplate.update("""
                INSERT INTO room_booking
                    (id, booking_no, room_id, applicant_id, topic, booking_date,
                     start_time, end_time, attendee_count, contact_phone, purpose, status, deleted)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                "BK-TEST-" + id,
                ROOM_ID,
                applicantId,
                "Mapper integration test",
                bookingDate,
                startTime,
                endTime,
                attendeeCount,
                "13800000000",
                "Verify mapper SQL",
                status,
                deleted
        );
    }
}

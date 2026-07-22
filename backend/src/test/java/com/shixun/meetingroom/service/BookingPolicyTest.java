package com.shixun.meetingroom.service;

import com.shixun.meetingroom.constant.RoomStatus;
import com.shixun.meetingroom.entity.MeetingRoom;
import com.shixun.meetingroom.exception.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookingPolicyTest {

    private BookingPolicy policy;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-07-18T02:00:00Z"),
                ZoneId.of("Asia/Shanghai")
        );
        policy = new BookingPolicy(clock);
    }

    @Test
    void rejectsPastStart() {
        assertThrows(BusinessException.class,
                () -> policy.validate(availableRoom(20), LocalDate.of(2026, 7, 18),
                        LocalTime.of(9, 30), LocalTime.of(10, 30), 8));
    }

    @Test
    void rejectsBeforeOpeningTime() {
        assertThrows(BusinessException.class,
                () -> policy.validate(availableRoom(20), LocalDate.of(2026, 7, 19),
                        LocalTime.of(7, 30), LocalTime.of(9, 0), 8));
    }

    @Test
    void rejectsEndAfterClosingTime() {
        assertThrows(BusinessException.class,
                () -> policy.validate(availableRoom(20), LocalDate.of(2026, 7, 19),
                        LocalTime.of(20, 0), LocalTime.of(21, 30), 8));
    }

    @Test
    void allowsOpeningAndClosingBoundaries() {
        assertDoesNotThrow(() -> policy.validate(availableRoom(20), LocalDate.of(2026, 7, 19),
                LocalTime.of(8, 0), LocalTime.of(21, 0), 20));
    }

    @Test
    void rejectsUnavailableRoom() {
        MeetingRoom room = availableRoom(20);
        room.setStatus(RoomStatus.MAINTENANCE);

        assertThrows(BusinessException.class,
                () -> policy.validate(room, LocalDate.of(2026, 7, 19),
                        LocalTime.of(10, 0), LocalTime.of(11, 0), 8));
    }

    @Test
    void rejectsAttendeesOverCapacity() {
        assertThrows(BusinessException.class,
                () -> policy.validate(availableRoom(6), LocalDate.of(2026, 7, 19),
                        LocalTime.of(10, 0), LocalTime.of(11, 0), 7));
    }

    private MeetingRoom availableRoom(int capacity) {
        MeetingRoom room = new MeetingRoom();
        room.setId(101L);
        room.setCapacity(capacity);
        room.setStatus(RoomStatus.AVAILABLE);
        room.setDeleted(0);
        return room;
    }
}

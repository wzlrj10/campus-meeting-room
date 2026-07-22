package com.shixun.meetingroom.service;

import com.shixun.meetingroom.constant.BookingStatus;
import com.shixun.meetingroom.entity.OperationLogEntity;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.mapper.OperationLogMapper;
import com.shixun.meetingroom.mapper.RoomBookingMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingCompletionServiceTest {

    private final RoomBookingMapper roomBookingMapper = mock(RoomBookingMapper.class);
    private final OperationLogMapper operationLogMapper = mock(OperationLogMapper.class);

    private BookingCompletionService completionService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-07-18T02:00:00Z"),
                ZoneId.of("Asia/Shanghai")
        );
        completionService = new BookingCompletionService(
                roomBookingMapper,
                operationLogMapper,
                new BookingPolicy(clock)
        );
    }

    @Test
    void completesApprovedBookingAtEndTime() {
        RoomBooking booking = approvedBooking(9001L);
        when(roomBookingMapper.selectExpiredApproved(
                LocalDate.of(2026, 7, 18), LocalTime.of(10, 0), 100
        )).thenReturn(List.of(booking));
        when(roomBookingMapper.updateStatusIfCurrent(
                9001L, BookingStatus.APPROVED, BookingStatus.COMPLETED
        )).thenReturn(1);

        int completed = completionService.completeExpiredBookings(100);

        assertEquals(1, completed);
        ArgumentCaptor<OperationLogEntity> captor = ArgumentCaptor.forClass(OperationLogEntity.class);
        verify(operationLogMapper).insert(captor.capture());
        OperationLogEntity log = captor.getValue();
        assertNull(log.getOperatorId());
        assertEquals("预约管理", log.getModuleName());
        assertEquals("系统自动完成预约", log.getActionName());
        assertEquals("RoomBooking", log.getTargetType());
        assertEquals(9001L, log.getTargetId());
        assertEquals("SUCCESS", log.getResultStatus());
    }

    @Test
    void doesNotCompletePendingOrFutureBooking() {
        when(roomBookingMapper.selectExpiredApproved(
                LocalDate.of(2026, 7, 18), LocalTime.of(10, 0), 100
        )).thenReturn(List.of());

        int completed = completionService.completeExpiredBookings(100);

        assertEquals(0, completed);
        verify(roomBookingMapper, never()).updateStatusIfCurrent(any(), any(), any());
        verify(operationLogMapper, never()).insert(any(OperationLogEntity.class));
    }

    @Test
    void zeroRowCompletionDoesNotWriteOperationLog() {
        when(roomBookingMapper.selectExpiredApproved(
                LocalDate.of(2026, 7, 18), LocalTime.of(10, 0), 100
        )).thenReturn(List.of(approvedBooking(9001L)));
        when(roomBookingMapper.updateStatusIfCurrent(
                9001L, BookingStatus.APPROVED, BookingStatus.COMPLETED
        )).thenReturn(0);

        int completed = completionService.completeExpiredBookings(100);

        assertEquals(0, completed);
        verify(operationLogMapper, never()).insert(any(OperationLogEntity.class));
    }

    private RoomBooking approvedBooking(Long id) {
        RoomBooking booking = new RoomBooking();
        booking.setId(id);
        booking.setStatus(BookingStatus.APPROVED);
        booking.setBookingDate(LocalDate.of(2026, 7, 18));
        booking.setStartTime(LocalTime.of(9, 0));
        booking.setEndTime(LocalTime.of(10, 0));
        booking.setDeleted(0);
        return booking;
    }
}

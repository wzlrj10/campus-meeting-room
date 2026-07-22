package com.shixun.meetingroom.service;

import com.shixun.meetingroom.constant.BookingStatus;
import com.shixun.meetingroom.constant.RoomStatus;
import com.shixun.meetingroom.dto.BookingCreateRequest;
import com.shixun.meetingroom.dto.BookingStatusRequest;
import com.shixun.meetingroom.entity.BookingStatusLog;
import com.shixun.meetingroom.entity.MeetingRoom;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.exception.BusinessException;
import com.shixun.meetingroom.mapper.BookingStatusLogMapper;
import com.shixun.meetingroom.mapper.MeetingRoomMapper;
import com.shixun.meetingroom.mapper.RoomBookingMapper;
import com.shixun.meetingroom.mapper.SysUserMapper;
import com.shixun.meetingroom.security.LoginUser;
import com.shixun.meetingroom.security.UserContext;
import com.shixun.meetingroom.service.impl.BookingServiceImpl;
import com.shixun.meetingroom.vo.BookingVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingServiceImplTest {

    private final RoomBookingMapper roomBookingMapper = mock(RoomBookingMapper.class);
    private final MeetingRoomMapper meetingRoomMapper = mock(MeetingRoomMapper.class);
    private final SysUserMapper sysUserMapper = mock(SysUserMapper.class);
    private final BookingStatusLogMapper statusLogMapper = mock(BookingStatusLogMapper.class);

    private BookingServiceImpl bookingService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-07-18T02:00:00Z"),
                ZoneId.of("Asia/Shanghai")
        );
        bookingService = new BookingServiceImpl(
                roomBookingMapper,
                meetingRoomMapper,
                sysUserMapper,
                statusLogMapper,
                new BookingPolicy(clock)
        );
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void createBookingLocksRoomBeforeCheckingConflict() {
        loginAsStudent();
        MeetingRoom room = availableRoom(20);
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(room);
        when(roomBookingMapper.countConflict(
                eq(101L), any(LocalDate.class), any(LocalTime.class), any(LocalTime.class), eq(null)
        )).thenReturn(0);
        assignInsertedBookingIds();

        bookingService.createBooking(validRequest());

        InOrder order = inOrder(meetingRoomMapper, roomBookingMapper);
        order.verify(meetingRoomMapper).selectByIdForUpdate(101L);
        order.verify(roomBookingMapper).countConflict(
                eq(101L), any(LocalDate.class), any(LocalTime.class), any(LocalTime.class), eq(null)
        );
    }

    @Test
    void createBookingRejectsTimeConflict() {
        loginAsStudent();
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(availableRoom(20));
        when(roomBookingMapper.countConflict(
                eq(101L), any(LocalDate.class), any(LocalTime.class), any(LocalTime.class), eq(null)
        )).thenReturn(1);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> bookingService.createBooking(validRequest()));

        assertEquals("该时段已有预约或待审批申请", exception.getMessage());
    }

    @Test
    void approvalRechecksRoomStatusUnderLock() {
        loginAsTeacher();
        RoomBooking booking = pendingBooking();
        MeetingRoom room = availableRoom(20);
        room.setStatus(RoomStatus.MAINTENANCE);
        when(roomBookingMapper.selectById(9001L)).thenReturn(booking);
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(room);
        when(roomBookingMapper.selectByIdForUpdate(9001L)).thenReturn(booking);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> bookingService.updateStatus(9001L, statusRequest(BookingStatus.APPROVED, "通过")));

        assertEquals("该会议室当前不可预约", exception.getMessage());
        InOrder order = inOrder(meetingRoomMapper, roomBookingMapper);
        order.verify(meetingRoomMapper).selectByIdForUpdate(101L);
        order.verify(roomBookingMapper).selectByIdForUpdate(9001L);
    }

    @Test
    void approvalRechecksCapacityUnderLock() {
        loginAsTeacher();
        RoomBooking booking = pendingBooking();
        booking.setAttendeeCount(12);
        when(roomBookingMapper.selectById(9001L)).thenReturn(booking);
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(availableRoom(10));
        when(roomBookingMapper.selectByIdForUpdate(9001L)).thenReturn(booking);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> bookingService.updateStatus(9001L, statusRequest(BookingStatus.APPROVED, "通过")));

        assertEquals("参会人数超过会议室容量", exception.getMessage());
    }

    @Test
    void rejectionRequiresReason() {
        loginAsTeacher();
        when(roomBookingMapper.selectById(9001L)).thenReturn(pendingBooking());

        BusinessException exception = assertThrows(BusinessException.class,
                () -> bookingService.updateStatus(9001L, statusRequest(BookingStatus.REJECTED, "   ")));

        assertEquals("驳回预约时必须填写原因", exception.getMessage());
        verify(roomBookingMapper, never()).updateApprovalStatusIfCurrent(
                any(), any(), any(), any(), any(), any()
        );
    }

    @Test
    void zeroRowApprovalIsReportedAsStale() {
        loginAsTeacher();
        stubPendingApproval();
        when(roomBookingMapper.updateApprovalStatusIfCurrent(
                eq(9001L), eq(BookingStatus.PENDING), eq(BookingStatus.APPROVED),
                eq(11L), any(), eq("通过")
        )).thenReturn(0);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> bookingService.updateStatus(9001L, statusRequest(BookingStatus.APPROVED, "通过")));

        assertEquals(409, exception.getCode());
        verify(statusLogMapper, never()).insert(any(BookingStatusLog.class));
    }

    @Test
    void cancellationPreservesApprovalRemark() {
        loginAsStudent();
        RoomBooking booking = approvedFutureBooking();
        booking.setApproveRemark("审批通过，请保持整洁");
        when(roomBookingMapper.selectById(9001L)).thenReturn(booking);
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(availableRoom(20));
        when(roomBookingMapper.selectByIdForUpdate(9001L)).thenReturn(booking);
        when(roomBookingMapper.updateStatusIfCurrent(
                9001L, BookingStatus.APPROVED, BookingStatus.CANCELLED
        )).thenReturn(1);

        bookingService.cancelBooking(9001L);

        assertEquals("审批通过，请保持整洁", booking.getApproveRemark());
        verify(roomBookingMapper, never()).updateById(any(RoomBooking.class));
        verify(roomBookingMapper).updateStatusIfCurrent(
                9001L, BookingStatus.APPROVED, BookingStatus.CANCELLED
        );
    }

    @Test
    void approvedBookingCannotBeCancelledAfterStart() {
        loginAsStudent();
        RoomBooking booking = approvedFutureBooking();
        booking.setBookingDate(LocalDate.of(2026, 7, 18));
        booking.setStartTime(LocalTime.of(9, 0));
        booking.setEndTime(LocalTime.of(11, 0));
        when(roomBookingMapper.selectById(9001L)).thenReturn(booking);
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(availableRoom(20));
        when(roomBookingMapper.selectByIdForUpdate(9001L)).thenReturn(booking);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> bookingService.cancelBooking(9001L));

        assertEquals("会议开始后不能取消预约", exception.getMessage());
        verify(roomBookingMapper, never()).updateStatusIfCurrent(any(), any(), any());
    }

    @Test
    void completedBookingCannotBeCancelled() {
        loginAsStudent();
        RoomBooking booking = approvedFutureBooking();
        booking.setStatus(BookingStatus.COMPLETED);
        when(roomBookingMapper.selectById(9001L)).thenReturn(booking);
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(availableRoom(20));
        when(roomBookingMapper.selectByIdForUpdate(9001L)).thenReturn(booking);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> bookingService.cancelBooking(9001L));

        assertEquals("当前状态不允许取消", exception.getMessage());
        verify(roomBookingMapper, never()).updateStatusIfCurrent(any(), any(), any());
    }

    @Test
    void competingApprovalAndRejectionOnlyOneSucceeds() {
        loginAsTeacher();
        when(roomBookingMapper.selectById(9001L)).thenAnswer(invocation -> pendingBooking());
        when(roomBookingMapper.selectByIdForUpdate(9001L)).thenAnswer(invocation -> pendingBooking());
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(availableRoom(20));
        when(meetingRoomMapper.selectById(101L)).thenReturn(availableRoom(20));
        when(roomBookingMapper.countConflict(
                eq(101L), any(LocalDate.class), any(LocalTime.class), any(LocalTime.class), eq(9001L)
        )).thenReturn(0);
        AtomicInteger currentStatus = new AtomicInteger(0);
        when(roomBookingMapper.updateApprovalStatusIfCurrent(
                eq(9001L), eq(BookingStatus.PENDING), any(), eq(11L), any(), any()
        )).thenAnswer(invocation -> currentStatus.getAndIncrement() == 0 ? 1 : 0);

        bookingService.updateStatus(9001L, statusRequest(BookingStatus.APPROVED, "通过"));
        BusinessException stale = assertThrows(BusinessException.class,
                () -> bookingService.updateStatus(9001L, statusRequest(BookingStatus.REJECTED, "时间冲突")));

        assertEquals(409, stale.getCode());
        verify(statusLogMapper).insert(any(BookingStatusLog.class));
    }

    @Test
    void successfulApprovalReturnsUpdatedStatusAndApprovalFields() {
        loginAsTeacher();
        stubPendingApproval();
        when(roomBookingMapper.updateApprovalStatusIfCurrent(
                eq(9001L), eq(BookingStatus.PENDING), eq(BookingStatus.APPROVED),
                eq(11L), any(), eq("请保持整洁")
        )).thenReturn(1);
        when(meetingRoomMapper.selectById(101L)).thenReturn(availableRoom(20));

        BookingVO result = bookingService.updateStatus(
                9001L,
                statusRequest(BookingStatus.APPROVED, "请保持整洁")
        );

        assertEquals(BookingStatus.APPROVED, result.getStatus());
        assertEquals(11L, result.getApproverId());
        assertEquals("请保持整洁", result.getApproveRemark());
        assertNotNull(result.getApproveTime());
    }

    @Test
    void generatedBookingNumbersFitSchemaAndDiffer() {
        loginAsStudent();
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(availableRoom(20));
        when(roomBookingMapper.countConflict(
                eq(101L), any(LocalDate.class), any(LocalTime.class), any(LocalTime.class), eq(null)
        )).thenReturn(0);
        assignInsertedBookingIds();

        bookingService.createBooking(validRequest());
        bookingService.createBooking(validRequest());

        ArgumentCaptor<RoomBooking> captor = ArgumentCaptor.forClass(RoomBooking.class);
        verify(roomBookingMapper, org.mockito.Mockito.times(2)).insert(captor.capture());
        List<RoomBooking> inserted = captor.getAllValues();
        String first = inserted.get(0).getBookingNo();
        String second = inserted.get(1).getBookingNo();
        assertTrue(first.matches("BK[A-F0-9]{30}"));
        assertTrue(second.matches("BK[A-F0-9]{30}"));
        assertEquals(32, first.length());
        assertNotEquals(first, second);
    }

    @Test
    void getBookingReturnsCurrentRecord() {
        RoomBooking booking = pendingBooking();
        when(roomBookingMapper.selectById(9001L)).thenReturn(booking);
        when(meetingRoomMapper.selectById(101L)).thenReturn(availableRoom(20));

        BookingVO result = bookingService.getBooking(9001L);

        assertEquals(9001L, result.getId());
        assertEquals(BookingStatus.PENDING, result.getStatus());
    }

    private void stubPendingApproval() {
        RoomBooking booking = pendingBooking();
        when(roomBookingMapper.selectById(9001L)).thenReturn(booking);
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(availableRoom(20));
        when(roomBookingMapper.selectByIdForUpdate(9001L)).thenReturn(booking);
        when(roomBookingMapper.countConflict(
                eq(101L), any(LocalDate.class), any(LocalTime.class), any(LocalTime.class), eq(9001L)
        )).thenReturn(0);
    }

    private void assignInsertedBookingIds() {
        AtomicInteger ids = new AtomicInteger(9000);
        when(roomBookingMapper.insert(any(RoomBooking.class))).thenAnswer(invocation -> {
            RoomBooking booking = invocation.getArgument(0);
            booking.setId((long) ids.incrementAndGet());
            return 1;
        });
    }

    private void loginAsStudent() {
        UserContext.set(new LoginUser(1L, "student01", "林一鸣", "STUDENT"));
    }

    private void loginAsTeacher() {
        UserContext.set(new LoginUser(11L, "teacher01", "周老师", "TEACHER"));
    }

    private BookingStatusRequest statusRequest(String status, String remark) {
        BookingStatusRequest request = new BookingStatusRequest();
        request.setStatus(status);
        request.setRemark(remark);
        return request;
    }

    private MeetingRoom availableRoom(int capacity) {
        MeetingRoom room = new MeetingRoom();
        room.setId(101L);
        room.setRoomName("明德楼 A201");
        room.setBuilding("明德楼");
        room.setStatus(RoomStatus.AVAILABLE);
        room.setCapacity(capacity);
        room.setDeleted(0);
        return room;
    }

    private RoomBooking pendingBooking() {
        RoomBooking booking = baseBooking();
        booking.setStatus(BookingStatus.PENDING);
        return booking;
    }

    private RoomBooking approvedFutureBooking() {
        RoomBooking booking = baseBooking();
        booking.setStatus(BookingStatus.APPROVED);
        return booking;
    }

    private RoomBooking baseBooking() {
        RoomBooking booking = new RoomBooking();
        booking.setId(9001L);
        booking.setBookingNo("BK000000000000000000000000000001");
        booking.setRoomId(101L);
        booking.setApplicantId(1L);
        booking.setTopic("项目讨论");
        booking.setBookingDate(LocalDate.of(2026, 7, 19));
        booking.setStartTime(LocalTime.of(9, 0));
        booking.setEndTime(LocalTime.of(10, 0));
        booking.setAttendeeCount(6);
        booking.setContactPhone("13800001001");
        booking.setPurpose("讨论实训项目接口设计");
        booking.setDeleted(0);
        return booking;
    }

    private BookingCreateRequest validRequest() {
        BookingCreateRequest request = new BookingCreateRequest();
        request.setRoomId(101L);
        request.setTopic("项目讨论");
        request.setBookingDate(LocalDate.of(2026, 7, 19));
        request.setStartTime(LocalTime.of(9, 0));
        request.setEndTime(LocalTime.of(10, 0));
        request.setAttendeeCount(6);
        request.setContactPhone("13800001001");
        request.setPurpose("讨论实训项目接口设计");
        return request;
    }
}

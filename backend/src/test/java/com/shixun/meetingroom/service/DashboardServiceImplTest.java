package com.shixun.meetingroom.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shixun.meetingroom.constant.BookingStatus;
import com.shixun.meetingroom.constant.RoleCode;
import com.shixun.meetingroom.entity.MeetingRoom;
import com.shixun.meetingroom.entity.OperationLogEntity;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.mapper.MeetingRoomMapper;
import com.shixun.meetingroom.mapper.OperationLogMapper;
import com.shixun.meetingroom.mapper.RoomBookingMapper;
import com.shixun.meetingroom.security.LoginUser;
import com.shixun.meetingroom.security.UserContext;
import com.shixun.meetingroom.service.impl.DashboardServiceImpl;
import com.shixun.meetingroom.vo.BookingVO;
import com.shixun.meetingroom.vo.DashboardVO;
import com.shixun.meetingroom.vo.ReportVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DashboardServiceImplTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 7, 18);

    private final MeetingRoomMapper meetingRoomMapper = mock(MeetingRoomMapper.class);
    private final RoomBookingMapper roomBookingMapper = mock(RoomBookingMapper.class);
    private final OperationLogMapper operationLogMapper = mock(OperationLogMapper.class);
    private final BookingService bookingService = mock(BookingService.class);

    private DashboardServiceImpl dashboardService;

    @BeforeAll
    static void initializeLambdaMetadata() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), "dashboard-test"),
                RoomBooking.class
        );
    }

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-07-18T02:00:00Z"),
                ZoneId.of("Asia/Shanghai")
        );
        dashboardService = new DashboardServiceImpl(
                meetingRoomMapper,
                roomBookingMapper,
                operationLogMapper,
                bookingService,
                new BookingPolicy(clock)
        );
        when(operationLogMapper.selectPage(
                ArgumentMatchers.<Page<OperationLogEntity>>any(),
                ArgumentMatchers.<Wrapper<OperationLogEntity>>any()
        )).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void todayScheduleContainsOnlyApprovedBookingsInAscendingOrder() {
        UserContext.set(new LoginUser(11L, "teacher01", "周老师", RoleCode.TEACHER));
        List<BookingVO> schedule = List.of(
                approvedBooking(9001L, LocalTime.of(9, 0)),
                approvedBooking(9002L, LocalTime.of(10, 30))
        );
        when(bookingService.listTodaySchedule(TODAY, null)).thenReturn(schedule);

        DashboardVO result = dashboardService.dashboard();

        assertEquals(List.of(9001L, 9002L), result.getTodayBookings().stream()
                .map(BookingVO::getId)
                .toList());
        assertTrue(result.getTodayBookings().stream()
                .allMatch(booking -> BookingStatus.APPROVED.equals(booking.getStatus())));
        verify(bookingService).listTodaySchedule(TODAY, null);
    }

    @Test
    void studentDashboardLimitsScheduleToApplicant() {
        UserContext.set(new LoginUser(42L, "student42", "林同学", RoleCode.STUDENT));
        List<BookingVO> schedule = List.of(approvedBooking(9010L, LocalTime.of(14, 0)));
        when(bookingService.listTodaySchedule(TODAY, 42L)).thenReturn(schedule);

        DashboardVO result = dashboardService.dashboard();

        assertEquals(schedule, result.getTodayBookings());
        verify(bookingService).listTodaySchedule(TODAY, 42L);
    }

    @Test
    void reportUsageCountsCompletedBookingsOnly() {
        MeetingRoom room = new MeetingRoom();
        room.setId(101L);
        room.setRoomName("明德楼 A201");
        room.setDeleted(0);
        when(meetingRoomMapper.selectList(ArgumentMatchers.<Wrapper<MeetingRoom>>any()))
                .thenReturn(List.of(room));
        when(roomBookingMapper.selectCount(ArgumentMatchers.<Wrapper<RoomBooking>>any()))
                .thenReturn(3L);

        ReportVO report = dashboardService.reports();

        assertEquals(List.of(new ReportVO.NameValue("明德楼 A201", 3L)), report.getRoomUsage());

        @SuppressWarnings({"rawtypes", "unchecked"})
        ArgumentCaptor<LambdaQueryWrapper<RoomBooking>> captor =
                ArgumentCaptor.forClass((Class) LambdaQueryWrapper.class);
        verify(roomBookingMapper, times(6)).selectCount(captor.capture());
        LambdaQueryWrapper<RoomBooking> usageQuery = captor.getAllValues().stream()
                .filter(wrapper -> {
                    wrapper.getSqlSegment();
                    return wrapper.getParamNameValuePairs().containsValue(101L);
                })
                .findFirst()
                .orElseThrow(() -> new AssertionError("未找到按会议室统计使用次数的查询条件"));
        Map<String, Object> parameters = usageQuery.getParamNameValuePairs();
        assertTrue(parameters.containsValue(BookingStatus.COMPLETED),
                "会议室使用次数必须包含 status = COMPLETED 条件");
        assertFalse(parameters.containsValue(BookingStatus.APPROVED),
                "会议室使用次数不能继续使用 status = APPROVED 条件");
    }

    private BookingVO approvedBooking(Long id, LocalTime startTime) {
        BookingVO booking = new BookingVO();
        booking.setId(id);
        booking.setBookingDate(TODAY);
        booking.setStartTime(startTime);
        booking.setEndTime(startTime.plusHours(1));
        booking.setStatus(BookingStatus.APPROVED);
        return booking;
    }
}

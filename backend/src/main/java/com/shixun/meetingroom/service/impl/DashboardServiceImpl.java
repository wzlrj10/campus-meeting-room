package com.shixun.meetingroom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shixun.meetingroom.constant.BookingStatus;
import com.shixun.meetingroom.constant.RoleCode;
import com.shixun.meetingroom.constant.RoomStatus;
import com.shixun.meetingroom.entity.MeetingRoom;
import com.shixun.meetingroom.entity.OperationLogEntity;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.mapper.MeetingRoomMapper;
import com.shixun.meetingroom.mapper.OperationLogMapper;
import com.shixun.meetingroom.mapper.RoomBookingMapper;
import com.shixun.meetingroom.security.LoginUser;
import com.shixun.meetingroom.security.UserContext;
import com.shixun.meetingroom.service.BookingService;
import com.shixun.meetingroom.service.BookingPolicy;
import com.shixun.meetingroom.service.DashboardService;
import com.shixun.meetingroom.vo.BookingVO;
import com.shixun.meetingroom.vo.DashboardVO;
import com.shixun.meetingroom.vo.OperationLogVO;
import com.shixun.meetingroom.vo.ReportVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final MeetingRoomMapper meetingRoomMapper;
    private final RoomBookingMapper roomBookingMapper;
    private final OperationLogMapper operationLogMapper;
    private final BookingService bookingService;
    private final BookingPolicy bookingPolicy;

    @Override
    public DashboardVO dashboard() {
        DashboardVO vo = new DashboardVO();
        vo.setRoomCount(meetingRoomMapper.selectCount(new LambdaQueryWrapper<MeetingRoom>().eq(MeetingRoom::getDeleted, 0)));
        vo.setAvailableRoomCount(meetingRoomMapper.selectCount(new LambdaQueryWrapper<MeetingRoom>()
                .eq(MeetingRoom::getDeleted, 0)
                .eq(MeetingRoom::getStatus, RoomStatus.AVAILABLE)));
        vo.setPendingBookingCount(roomBookingMapper.selectCount(new LambdaQueryWrapper<RoomBooking>()
                .eq(RoomBooking::getDeleted, 0)
                .eq(RoomBooking::getStatus, BookingStatus.PENDING)));
        vo.setApprovedBookingCount(roomBookingMapper.selectCount(new LambdaQueryWrapper<RoomBooking>()
                .eq(RoomBooking::getDeleted, 0)
                .eq(RoomBooking::getStatus, BookingStatus.APPROVED)));
        LoginUser user = UserContext.get();
        vo.setMyBookingCount(user == null ? 0L : roomBookingMapper.selectCount(new LambdaQueryWrapper<RoomBooking>()
                .eq(RoomBooking::getDeleted, 0)
                .eq(RoomBooking::getApplicantId, user.getUserId())));
        vo.setTodayBookings(todayBookings());
        vo.setRecentLogs(recentLogs(5));
        return vo;
    }

    @Override
    public ReportVO reports() {
        ReportVO report = new ReportVO();
        List<MeetingRoom> rooms = meetingRoomMapper.selectList(new LambdaQueryWrapper<MeetingRoom>()
                .eq(MeetingRoom::getDeleted, 0));
        report.setRoomUsage(rooms.stream()
                .map(room -> new ReportVO.NameValue(room.getRoomName(), roomBookingMapper.selectCount(new LambdaQueryWrapper<RoomBooking>()
                        .eq(RoomBooking::getDeleted, 0)
                        .eq(RoomBooking::getStatus, BookingStatus.COMPLETED)
                        .eq(RoomBooking::getRoomId, room.getId()))))
                .toList());
        report.setStatusDistribution(List.of(
                new ReportVO.NameValue("待审批", countByStatus(BookingStatus.PENDING)),
                new ReportVO.NameValue("已通过", countByStatus(BookingStatus.APPROVED)),
                new ReportVO.NameValue("已驳回", countByStatus(BookingStatus.REJECTED)),
                new ReportVO.NameValue("已取消", countByStatus(BookingStatus.CANCELLED)),
                new ReportVO.NameValue("已完成", countByStatus(BookingStatus.COMPLETED))
        ));
        return report;
    }

    @Override
    public List<OperationLogVO> recentLogs(Integer limit) {
        Page<OperationLogEntity> page = operationLogMapper.selectPage(new Page<>(1, limit == null ? 10 : limit),
                new LambdaQueryWrapper<OperationLogEntity>()
                        .orderByDesc(OperationLogEntity::getCreateTime));
        return page.getRecords().stream().map(this::toOperationLogVO).toList();
    }

    private List<BookingVO> todayBookings() {
        LoginUser user = UserContext.get();
        Long applicantId = user != null && RoleCode.STUDENT.equals(user.getRoleCode())
                ? user.getUserId()
                : null;
        return bookingService.listTodaySchedule(bookingPolicy.today(), applicantId);
    }

    private Long countByStatus(String status) {
        return roomBookingMapper.selectCount(new LambdaQueryWrapper<RoomBooking>()
                .eq(RoomBooking::getDeleted, 0)
                .eq(RoomBooking::getStatus, status));
    }

    private OperationLogVO toOperationLogVO(OperationLogEntity log) {
        OperationLogVO vo = new OperationLogVO();
        vo.setId(log.getId());
        vo.setOperatorName(log.getOperatorName());
        vo.setModuleName(log.getModuleName());
        vo.setActionName(log.getActionName());
        vo.setRequestMethod(log.getRequestMethod());
        vo.setRequestUri(log.getRequestUri());
        vo.setResultStatus(log.getResultStatus());
        vo.setCostMs(log.getCostMs());
        vo.setCreateTime(log.getCreateTime());
        return vo;
    }
}

package com.shixun.meetingroom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.constant.BookingStatus;
import com.shixun.meetingroom.dto.BookingCreateRequest;
import com.shixun.meetingroom.dto.BookingQuery;
import com.shixun.meetingroom.dto.BookingStatusRequest;
import com.shixun.meetingroom.entity.BookingStatusLog;
import com.shixun.meetingroom.entity.MeetingRoom;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.entity.SysUser;
import com.shixun.meetingroom.exception.BusinessException;
import com.shixun.meetingroom.mapper.BookingStatusLogMapper;
import com.shixun.meetingroom.mapper.MeetingRoomMapper;
import com.shixun.meetingroom.mapper.RoomBookingMapper;
import com.shixun.meetingroom.mapper.SysUserMapper;
import com.shixun.meetingroom.security.LoginUser;
import com.shixun.meetingroom.security.UserContext;
import com.shixun.meetingroom.service.BookingPolicy;
import com.shixun.meetingroom.service.BookingService;
import com.shixun.meetingroom.vo.BookingVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {

    private final RoomBookingMapper roomBookingMapper;
    private final MeetingRoomMapper meetingRoomMapper;
    private final SysUserMapper sysUserMapper;
    private final BookingStatusLogMapper bookingStatusLogMapper;
    private final BookingPolicy bookingPolicy;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BookingVO createBooking(BookingCreateRequest request) {
        LoginUser loginUser = requireLoginUser();
        bookingPolicy.validateInterval(
                request.getBookingDate(), request.getStartTime(), request.getEndTime());
        MeetingRoom room = meetingRoomMapper.selectByIdForUpdate(request.getRoomId());
        bookingPolicy.validate(
                room,
                request.getBookingDate(),
                request.getStartTime(),
                request.getEndTime(),
                request.getAttendeeCount()
        );
        int conflictCount = roomBookingMapper.countConflict(
                room.getId(),
                request.getBookingDate(),
                request.getStartTime(),
                request.getEndTime(),
                null
        );
        if (conflictCount > 0) {
            throw new BusinessException("该时段已有预约或待审批申请");
        }

        RoomBooking booking = new RoomBooking();
        booking.setBookingNo(nextBookingNo());
        booking.setRoomId(request.getRoomId());
        booking.setApplicantId(loginUser.getUserId());
        booking.setTopic(request.getTopic());
        booking.setBookingDate(request.getBookingDate());
        booking.setStartTime(request.getStartTime());
        booking.setEndTime(request.getEndTime());
        booking.setAttendeeCount(request.getAttendeeCount());
        booking.setContactPhone(request.getContactPhone());
        booking.setPurpose(request.getPurpose());
        booking.setAttachmentUrl(request.getAttachmentUrl());
        booking.setStatus(BookingStatus.PENDING);
        booking.setDeleted(0);
        roomBookingMapper.insert(booking);
        saveStatusLog(booking.getId(), null, BookingStatus.PENDING, loginUser.getUserId(), "提交预约申请");
        return toBookingVO(booking);
    }

    @Override
    public PageResult<BookingVO> pageMyBookings(BookingQuery query) {
        LoginUser loginUser = requireLoginUser();
        return pageBookings(query, loginUser.getUserId());
    }

    @Override
    public PageResult<BookingVO> pageAllBookings(BookingQuery query) {
        return pageBookings(query, null);
    }

    @Override
    public BookingVO getBooking(Long bookingId) {
        return toBookingVO(getExistingBooking(bookingId));
    }

    @Override
    public List<BookingVO> listTodaySchedule(java.time.LocalDate date, Long applicantId) {
        return roomBookingMapper.selectTodaySchedule(date, applicantId).stream()
                .map(this::toBookingVO)
                .toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public BookingVO updateStatus(Long bookingId, BookingStatusRequest request) {
        LoginUser loginUser = requireLoginUser();
        String newStatus = request.getStatus();
        if (!BookingStatus.APPROVED.equals(newStatus) && !BookingStatus.REJECTED.equals(newStatus)) {
            throw new BusinessException("审批状态只能为 APPROVED 或 REJECTED");
        }
        String remark = StringUtils.hasText(request.getRemark()) ? request.getRemark().trim() : null;
        if (BookingStatus.REJECTED.equals(newStatus) && !StringUtils.hasText(remark)) {
            throw new BusinessException("驳回预约时必须填写原因");
        }

        RoomBooking observed = getExistingBooking(bookingId);
        if (!BookingStatus.PENDING.equals(observed.getStatus())) {
            throw new BusinessException("只有待审批预约可以审批");
        }
        MeetingRoom room = meetingRoomMapper.selectByIdForUpdate(observed.getRoomId());
        RoomBooking booking = roomBookingMapper.selectByIdForUpdate(bookingId);
        if (booking == null || Objects.equals(booking.getDeleted(), 1)) {
            throw staleTransition();
        }
        if (!BookingStatus.PENDING.equals(booking.getStatus())) {
            throw staleTransition();
        }

        if (BookingStatus.APPROVED.equals(newStatus)) {
            bookingPolicy.validate(
                    room,
                    booking.getBookingDate(),
                    booking.getStartTime(),
                    booking.getEndTime(),
                    booking.getAttendeeCount()
            );
            int conflictCount = roomBookingMapper.countConflict(
                    booking.getRoomId(),
                    booking.getBookingDate(),
                    booking.getStartTime(),
                    booking.getEndTime(),
                    booking.getId()
            );
            if (conflictCount > 0) {
                throw new BusinessException("该时段已有预约或待审批申请");
            }
        }

        LocalDateTime approveTime = bookingPolicy.now();
        int changed = roomBookingMapper.updateApprovalStatusIfCurrent(
                booking.getId(),
                BookingStatus.PENDING,
                newStatus,
                loginUser.getUserId(),
                approveTime,
                remark
        );
        if (changed != 1) {
            throw staleTransition();
        }

        booking.setStatus(newStatus);
        booking.setApproverId(loginUser.getUserId());
        booking.setApproveTime(approveTime);
        booking.setApproveRemark(remark);
        saveStatusLog(
                booking.getId(), BookingStatus.PENDING, newStatus,
                loginUser.getUserId(), remark
        );
        return toBookingVO(booking);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelBooking(Long bookingId) {
        LoginUser loginUser = requireLoginUser();
        RoomBooking observed = getExistingBooking(bookingId);
        meetingRoomMapper.selectByIdForUpdate(observed.getRoomId());
        RoomBooking booking = roomBookingMapper.selectByIdForUpdate(bookingId);
        if (booking == null || Objects.equals(booking.getDeleted(), 1)) {
            throw staleTransition();
        }
        if (!Objects.equals(booking.getApplicantId(), loginUser.getUserId())) {
            throw new BusinessException(403, "只能取消自己的预约");
        }
        if (!BookingStatus.PENDING.equals(booking.getStatus()) && !BookingStatus.APPROVED.equals(booking.getStatus())) {
            if (BookingStatus.PENDING.equals(observed.getStatus())
                    || BookingStatus.APPROVED.equals(observed.getStatus())) {
                throw staleTransition();
            }
            throw new BusinessException("当前状态不允许取消");
        }
        if (BookingStatus.APPROVED.equals(booking.getStatus()) && bookingPolicy.hasStarted(booking)) {
            throw new BusinessException("会议开始后不能取消预约");
        }
        String oldStatus = booking.getStatus();
        int changed = roomBookingMapper.updateStatusIfCurrent(
                booking.getId(), oldStatus, BookingStatus.CANCELLED);
        if (changed != 1) {
            throw staleTransition();
        }
        booking.setStatus(BookingStatus.CANCELLED);
        saveStatusLog(booking.getId(), oldStatus, BookingStatus.CANCELLED, loginUser.getUserId(), "用户主动取消");
    }

    private PageResult<BookingVO> pageBookings(BookingQuery query, Long applicantId) {
        Page<RoomBooking> page = roomBookingMapper.selectPage(new Page<>(query.getCurrent(), query.getSize()),
                new LambdaQueryWrapper<RoomBooking>()
                        .eq(applicantId != null, RoomBooking::getApplicantId, applicantId)
                        .eq(StringUtils.hasText(query.getStatus()), RoomBooking::getStatus, query.getStatus())
                        .eq(query.getBookingDate() != null, RoomBooking::getBookingDate, query.getBookingDate())
                        .eq(query.getRoomId() != null, RoomBooking::getRoomId, query.getRoomId())
                        .like(StringUtils.hasText(query.getKeyword()), RoomBooking::getTopic, query.getKeyword())
                        .eq(RoomBooking::getDeleted, 0)
                        .orderByDesc(RoomBooking::getBookingDate)
                        .orderByDesc(RoomBooking::getStartTime));
        List<BookingVO> records = page.getRecords().stream().map(this::toBookingVO).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    private RoomBooking getExistingBooking(Long bookingId) {
        RoomBooking booking = roomBookingMapper.selectById(bookingId);
        if (booking == null || Objects.equals(booking.getDeleted(), 1)) {
            throw new BusinessException("预约记录不存在");
        }
        return booking;
    }

    private LoginUser requireLoginUser() {
        LoginUser user = UserContext.get();
        if (user == null) {
            throw new BusinessException(401, "请先登录");
        }
        return user;
    }

    private void saveStatusLog(Long bookingId, String oldStatus, String newStatus, Long operatorId, String remark) {
        BookingStatusLog log = new BookingStatusLog();
        log.setBookingId(bookingId);
        log.setOldStatus(oldStatus);
        log.setNewStatus(newStatus);
        log.setOperatorId(operatorId);
        log.setRemark(remark);
        bookingStatusLogMapper.insert(log);
    }

    private String nextBookingNo() {
        return "BK" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 30).toUpperCase();
    }

    private BusinessException staleTransition() {
        return new BusinessException(409, "预约状态已被其他操作更新，请刷新后重试");
    }

    private BookingVO toBookingVO(RoomBooking booking) {
        BookingVO vo = new BookingVO();
        vo.setId(booking.getId());
        vo.setBookingNo(booking.getBookingNo());
        vo.setRoomId(booking.getRoomId());
        vo.setApplicantId(booking.getApplicantId());
        vo.setTopic(booking.getTopic());
        vo.setBookingDate(booking.getBookingDate());
        vo.setStartTime(booking.getStartTime());
        vo.setEndTime(booking.getEndTime());
        vo.setAttendeeCount(booking.getAttendeeCount());
        vo.setContactPhone(booking.getContactPhone());
        vo.setPurpose(booking.getPurpose());
        vo.setStatus(booking.getStatus());
        vo.setApproverId(booking.getApproverId());
        vo.setApproveTime(booking.getApproveTime());
        vo.setApproveRemark(booking.getApproveRemark());
        vo.setAttachmentUrl(booking.getAttachmentUrl());
        vo.setCreateTime(booking.getCreateTime());

        MeetingRoom room = meetingRoomMapper.selectById(booking.getRoomId());
        if (room != null) {
            vo.setRoomName(room.getRoomName());
            vo.setBuilding(room.getBuilding());
        }
        SysUser applicant = sysUserMapper.selectById(booking.getApplicantId());
        if (applicant != null) {
            vo.setApplicantName(applicant.getRealName());
            vo.setApplicantDepartment(applicant.getDepartment());
        }
        if (booking.getApproverId() != null) {
            SysUser approver = sysUserMapper.selectById(booking.getApproverId());
            vo.setApproverName(approver == null ? null : approver.getRealName());
        }
        return vo;
    }
}

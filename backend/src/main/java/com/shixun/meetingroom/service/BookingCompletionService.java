package com.shixun.meetingroom.service;

import com.shixun.meetingroom.constant.BookingStatus;
import com.shixun.meetingroom.entity.OperationLogEntity;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.mapper.OperationLogMapper;
import com.shixun.meetingroom.mapper.RoomBookingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingCompletionService {

    private final RoomBookingMapper roomBookingMapper;
    private final OperationLogMapper operationLogMapper;
    private final BookingPolicy bookingPolicy;

    @Transactional(rollbackFor = Exception.class)
    public int completeExpiredBookings(int limit) {
        LocalDateTime now = bookingPolicy.now();
        List<RoomBooking> expired = roomBookingMapper.selectExpiredApproved(
                now.toLocalDate(), now.toLocalTime(), limit);
        int completed = 0;
        for (RoomBooking booking : expired) {
            int changed = roomBookingMapper.updateStatusIfCurrent(
                    booking.getId(), BookingStatus.APPROVED, BookingStatus.COMPLETED);
            if (changed != 1) {
                continue;
            }
            operationLogMapper.insert(completionLog(booking.getId()));
            completed++;
        }
        return completed;
    }

    private OperationLogEntity completionLog(Long bookingId) {
        OperationLogEntity log = new OperationLogEntity();
        log.setModuleName("预约管理");
        log.setActionName("系统自动完成预约");
        log.setTargetType("RoomBooking");
        log.setTargetId(bookingId);
        log.setResultStatus("SUCCESS");
        return log;
    }
}

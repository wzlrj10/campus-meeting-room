package com.shixun.meetingroom.service;

import com.shixun.meetingroom.constant.RoomStatus;
import com.shixun.meetingroom.entity.MeetingRoom;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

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
        if (!start.isBefore(end)) {
            throw new BusinessException("结束时间必须晚于开始时间");
        }
        if (start.isBefore(OPEN_AT) || end.isAfter(CLOSE_AT)) {
            throw new BusinessException("预约时间必须在 08:00 至 21:00 之间");
        }
        if (LocalDateTime.of(date, start).isBefore(now())) {
            throw new BusinessException("不能预约过去的时间");
        }
    }

    public boolean hasStarted(RoomBooking booking) {
        return !LocalDateTime.of(booking.getBookingDate(), booking.getStartTime()).isAfter(now());
    }

    public boolean hasEnded(RoomBooking booking) {
        return !LocalDateTime.of(booking.getBookingDate(), booking.getEndTime()).isAfter(now());
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    public LocalDate today() {
        return now().toLocalDate();
    }

    public LocalTime nowTime() {
        return now().toLocalTime();
    }
}

package com.shixun.meetingroom.vo;

import lombok.Data;

import java.util.List;

@Data
public class DashboardVO {

    private Long roomCount;
    private Long availableRoomCount;
    private Long pendingBookingCount;
    private Long approvedBookingCount;
    private Long myBookingCount;
    private List<BookingVO> todayBookings;
    private List<OperationLogVO> recentLogs;
}

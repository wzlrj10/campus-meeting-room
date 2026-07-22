package com.shixun.meetingroom.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class BookingVO {

    private Long id;
    private String bookingNo;
    private Long roomId;
    private String roomName;
    private String building;
    private Long applicantId;
    private String applicantName;
    private String applicantDepartment;
    private String topic;
    private LocalDate bookingDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer attendeeCount;
    private String contactPhone;
    private String purpose;
    private String status;
    private Long approverId;
    private String approverName;
    private LocalDateTime approveTime;
    private String approveRemark;
    private String attachmentUrl;
    private LocalDateTime createTime;
}

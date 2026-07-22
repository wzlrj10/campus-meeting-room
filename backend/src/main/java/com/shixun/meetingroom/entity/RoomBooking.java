package com.shixun.meetingroom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@TableName("room_booking")
public class RoomBooking {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String bookingNo;
    private Long roomId;
    private Long applicantId;
    private String topic;
    private LocalDate bookingDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer attendeeCount;
    private String contactPhone;
    private String purpose;
    private String status;
    private Long approverId;
    private LocalDateTime approveTime;
    private String approveRemark;
    private String attachmentUrl;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

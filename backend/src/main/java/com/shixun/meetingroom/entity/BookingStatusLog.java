package com.shixun.meetingroom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("booking_status_log")
public class BookingStatusLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long bookingId;
    private String oldStatus;
    private String newStatus;
    private Long operatorId;
    private String remark;
    private LocalDateTime createTime;
}

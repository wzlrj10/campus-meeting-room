package com.shixun.meetingroom.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class BookingCreateRequest {

    @NotNull(message = "请选择会议室")
    private Long roomId;

    @NotBlank(message = "请输入会议主题")
    private String topic;

    @NotNull(message = "请选择预约日期")
    private LocalDate bookingDate;

    @NotNull(message = "请选择开始时间")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @NotNull(message = "请选择结束时间")
    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    @NotNull(message = "请输入参会人数")
    @Min(value = 1, message = "参会人数必须大于0")
    private Integer attendeeCount;

    @NotBlank(message = "请输入联系电话")
    private String contactPhone;

    @NotBlank(message = "请输入用途说明")
    private String purpose;

    private String attachmentUrl;
}

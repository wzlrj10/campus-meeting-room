package com.shixun.meetingroom.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class BookingStatusRequest {

    @NotBlank(message = "请选择审批状态")
    private String status;

    private String remark;
}

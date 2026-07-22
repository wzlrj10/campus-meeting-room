package com.shixun.meetingroom.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RoomSaveRequest {

    @NotBlank(message = "请输入会议室名称")
    private String roomName;

    @NotBlank(message = "请输入楼宇")
    private String building;

    @NotNull(message = "请输入楼层")
    private Integer floorNo;

    @NotNull(message = "请输入容量")
    @Min(value = 1, message = "容量必须大于0")
    private Integer capacity;

    private Long managerId;
    private String status;
    private String location;
    private String description;
    private String coverUrl;
}

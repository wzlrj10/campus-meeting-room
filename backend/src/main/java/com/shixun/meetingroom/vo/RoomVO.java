package com.shixun.meetingroom.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class RoomVO {

    private Long id;
    private String roomName;
    private String building;
    private Integer floorNo;
    private Integer capacity;
    private Long managerId;
    private String managerName;
    private String status;
    private String location;
    private String description;
    private String coverUrl;
    private List<String> equipmentNames;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

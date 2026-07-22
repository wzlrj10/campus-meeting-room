package com.shixun.meetingroom.dto;

import lombok.Data;

@Data
public class RoomQuery {

    private String keyword;
    private String building;
    private String status;
    private Integer minCapacity;
    private Long current = 1L;
    private Long size = 10L;
}

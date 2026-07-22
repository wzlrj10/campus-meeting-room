package com.shixun.meetingroom.dto;

import lombok.Data;

@Data
public class UserQuery {

    private String keyword;
    private String roleCode;
    private Long current = 1L;
    private Long size = 10L;
}

package com.shixun.meetingroom.vo;

import lombok.Data;

@Data
public class UserProfileVO {

    private Long id;
    private String username;
    private String realName;
    private String roleCode;
    private String roleName;
    private String department;
    private String phone;
    private String email;
    private String avatarUrl;
}

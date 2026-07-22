package com.shixun.meetingroom.vo;

import lombok.Data;

@Data
public class UserManageVO {

    private Long id;
    private String username;
    private String realName;
    private String roleCode;
    private String roleName;
    private String department;
    private String phone;
    private String email;
    private Integer status;
}

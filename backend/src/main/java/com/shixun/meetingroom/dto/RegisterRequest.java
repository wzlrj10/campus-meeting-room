package com.shixun.meetingroom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank(message = "请输入账号")
    @Size(min = 4, max = 40, message = "账号长度需为4到40位")
    private String username;

    @NotBlank(message = "请输入密码")
    @Size(min = 6, max = 32, message = "密码长度需为6到32位")
    private String password;

    @NotBlank(message = "请输入真实姓名")
    private String realName;

    @NotBlank(message = "请选择注册身份")
    @Pattern(regexp = "STUDENT|TEACHER|SYS_ADMIN", message = "注册身份不正确")
    private String roleCode;

    @NotBlank(message = "请输入班级或部门")
    private String department;

    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    private String email;
}

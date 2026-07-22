package com.shixun.meetingroom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PasswordUpdateRequest {

    @NotBlank(message = "请输入新密码")
    @Size(min = 6, max = 32, message = "新密码长度应为 6 到 32 位")
    private String newPassword;
}

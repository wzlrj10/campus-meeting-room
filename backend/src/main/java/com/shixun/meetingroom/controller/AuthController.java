package com.shixun.meetingroom.controller;

import com.shixun.meetingroom.common.Result;
import com.shixun.meetingroom.dto.LoginRequest;
import com.shixun.meetingroom.dto.RegisterRequest;
import com.shixun.meetingroom.log.OperationLog;
import com.shixun.meetingroom.service.AuthService;
import com.shixun.meetingroom.vo.LoginResponse;
import com.shixun.meetingroom.vo.UserProfileVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户认证")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "登录")
    @OperationLog(module = "用户认证", action = "用户登录")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }

    @Operation(summary = "用户注册")
    @OperationLog(module = "用户认证", action = "用户注册")
    @PostMapping("/register")
    public Result<UserProfileVO> register(@Valid @RequestBody RegisterRequest request) {
        return Result.success(authService.register(request));
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public Result<UserProfileVO> me() {
        return Result.success(authService.currentUser());
    }
}

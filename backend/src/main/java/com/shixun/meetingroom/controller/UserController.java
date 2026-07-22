package com.shixun.meetingroom.controller;

import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.common.Result;
import com.shixun.meetingroom.constant.RoleCode;
import com.shixun.meetingroom.dto.ChangePasswordRequest;
import com.shixun.meetingroom.dto.PasswordUpdateRequest;
import com.shixun.meetingroom.dto.UserQuery;
import com.shixun.meetingroom.log.OperationLog;
import com.shixun.meetingroom.security.RequireRole;
import com.shixun.meetingroom.service.UserService;
import com.shixun.meetingroom.vo.UserManageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户密码管理")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "修改自己的密码")
    @OperationLog(module = "用户管理", action = "修改自己的密码")
    @PostMapping("/password")
    public Result<Void> changeOwnPassword(@Valid @RequestBody ChangePasswordRequest request) {
        userService.changeOwnPassword(request);
        return Result.success();
    }

    @Operation(summary = "查询可管理用户")
    @RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
    @GetMapping
    public Result<PageResult<UserManageVO>> pageUsers(UserQuery query) {
        return Result.success(userService.pageManageableUsers(query));
    }

    @Operation(summary = "修改用户密码")
    @OperationLog(module = "用户管理", action = "修改用户密码")
    @RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
    @PutMapping("/{id}/password")
    public Result<Void> updateUserPassword(@PathVariable Long id, @Valid @RequestBody PasswordUpdateRequest request) {
        userService.updateUserPassword(id, request);
        return Result.success();
    }

    @Operation(summary = "重置用户密码")
    @OperationLog(module = "用户管理", action = "重置用户密码")
    @RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
    @PostMapping("/{id}/password/reset")
    public Result<Void> resetUserPassword(@PathVariable Long id) {
        userService.resetUserPassword(id);
        return Result.success();
    }
}

package com.shixun.meetingroom.controller;

import com.shixun.meetingroom.common.Result;
import com.shixun.meetingroom.constant.RoleCode;
import com.shixun.meetingroom.security.RequireRole;
import com.shixun.meetingroom.service.DashboardService;
import com.shixun.meetingroom.vo.DashboardVO;
import com.shixun.meetingroom.vo.OperationLogVO;
import com.shixun.meetingroom.vo.ReportVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "统计与日志")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "工作台概览")
    @GetMapping("/dashboard")
    public Result<DashboardVO> dashboard() {
        return Result.success(dashboardService.dashboard());
    }

    @Operation(summary = "统计图表数据")
    @RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
    @GetMapping("/reports")
    public Result<ReportVO> reports() {
        return Result.success(dashboardService.reports());
    }

    @Operation(summary = "近期操作日志")
    @RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
    @GetMapping("/logs/recent")
    public Result<List<OperationLogVO>> recentLogs(@RequestParam(defaultValue = "10") Integer limit) {
        return Result.success(dashboardService.recentLogs(limit));
    }
}

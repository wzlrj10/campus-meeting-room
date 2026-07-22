package com.shixun.meetingroom.controller;

import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.common.Result;
import com.shixun.meetingroom.constant.RoleCode;
import com.shixun.meetingroom.dto.BookingQuery;
import com.shixun.meetingroom.dto.BookingStatusRequest;
import com.shixun.meetingroom.log.OperationLog;
import com.shixun.meetingroom.security.RequireRole;
import com.shixun.meetingroom.service.BookingService;
import com.shixun.meetingroom.vo.BookingVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "管理员预约审批")
@RestController
@RequestMapping("/api/admin/bookings")
@RequiredArgsConstructor
@RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
public class AdminBookingController {

    private final BookingService bookingService;

    @Operation(summary = "管理员查询全部预约")
    @GetMapping
    public Result<PageResult<BookingVO>> allBookings(BookingQuery query) {
        return Result.success(bookingService.pageAllBookings(query));
    }

    @Operation(summary = "管理员查询预约详情")
    @GetMapping("/{id}")
    public Result<BookingVO> bookingDetail(@PathVariable Long id) {
        return Result.success(bookingService.getBooking(id));
    }

    @Operation(summary = "审批预约")
    @OperationLog(module = "预约审批", action = "审批预约")
    @PutMapping("/{id}/status")
    public Result<BookingVO> updateStatus(@PathVariable Long id, @Valid @RequestBody BookingStatusRequest request) {
        return Result.success(bookingService.updateStatus(id, request));
    }
}

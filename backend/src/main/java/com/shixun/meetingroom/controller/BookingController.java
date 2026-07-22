package com.shixun.meetingroom.controller;

import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.common.Result;
import com.shixun.meetingroom.dto.BookingCreateRequest;
import com.shixun.meetingroom.dto.BookingQuery;
import com.shixun.meetingroom.log.OperationLog;
import com.shixun.meetingroom.service.BookingService;
import com.shixun.meetingroom.vo.BookingVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "预约管理")
@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @Operation(summary = "提交预约申请")
    @OperationLog(module = "预约管理", action = "提交预约")
    @PostMapping
    public Result<BookingVO> createBooking(@Valid @RequestBody BookingCreateRequest request) {
        return Result.success(bookingService.createBooking(request));
    }

    @Operation(summary = "我的预约列表")
    @GetMapping("/mine")
    public Result<PageResult<BookingVO>> myBookings(BookingQuery query) {
        return Result.success(bookingService.pageMyBookings(query));
    }

    @Operation(summary = "取消自己的预约")
    @OperationLog(module = "预约管理", action = "取消预约")
    @DeleteMapping("/{id}")
    public Result<Void> cancelBooking(@PathVariable Long id) {
        bookingService.cancelBooking(id);
        return Result.success();
    }
}

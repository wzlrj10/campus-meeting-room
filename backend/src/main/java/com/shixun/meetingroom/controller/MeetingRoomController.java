package com.shixun.meetingroom.controller;

import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.common.Result;
import com.shixun.meetingroom.constant.RoleCode;
import com.shixun.meetingroom.dto.RoomQuery;
import com.shixun.meetingroom.dto.RoomSaveRequest;
import com.shixun.meetingroom.log.OperationLog;
import com.shixun.meetingroom.security.RequireRole;
import com.shixun.meetingroom.service.MeetingRoomService;
import com.shixun.meetingroom.vo.RoomAvailabilityVO;
import com.shixun.meetingroom.vo.RoomVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "会议室管理")
@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class MeetingRoomController {

    private final MeetingRoomService meetingRoomService;

    @Operation(summary = "分页查询会议室")
    @GetMapping
    public Result<PageResult<RoomVO>> pageRooms(RoomQuery query) {
        return Result.success(meetingRoomService.pageRooms(query));
    }

    @Operation(summary = "查询会议室楼栋")
    @GetMapping("/buildings")
    public Result<List<String>> listBuildings() {
        return Result.success(meetingRoomService.listBuildings());
    }

    @Operation(summary = "会议室详情")
    @GetMapping("/{id}")
    public Result<RoomVO> getRoom(@PathVariable Long id) {
        return Result.success(meetingRoomService.getRoom(id));
    }

    @Operation(summary = "会议室空闲时段")
    @GetMapping("/{id}/availability")
    public Result<RoomAvailabilityVO> availability(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.success(meetingRoomService.availability(id, date));
    }

    @Operation(summary = "新增会议室")
    @OperationLog(module = "会议室管理", action = "新增会议室")
    @RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
    @PostMapping
    public Result<RoomVO> createRoom(@Valid @RequestBody RoomSaveRequest request) {
        return Result.success(meetingRoomService.createRoom(request));
    }

    @Operation(summary = "修改会议室")
    @OperationLog(module = "会议室管理", action = "修改会议室")
    @RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
    @PutMapping("/{id}")
    public Result<RoomVO> updateRoom(@PathVariable Long id, @Valid @RequestBody RoomSaveRequest request) {
        return Result.success(meetingRoomService.updateRoom(id, request));
    }

    @Operation(summary = "删除会议室")
    @OperationLog(module = "会议室管理", action = "删除会议室")
    @RequireRole({RoleCode.TEACHER, RoleCode.SYS_ADMIN})
    @DeleteMapping("/{id}")
    public Result<Void> deleteRoom(@PathVariable Long id) {
        meetingRoomService.deleteRoom(id);
        return Result.success();
    }
}

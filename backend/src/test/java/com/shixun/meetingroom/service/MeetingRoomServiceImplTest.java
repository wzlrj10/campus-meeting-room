package com.shixun.meetingroom.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.shixun.meetingroom.constant.RoomStatus;
import com.shixun.meetingroom.dto.RoomSaveRequest;
import com.shixun.meetingroom.entity.MeetingRoom;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.entity.RoomEquipment;
import com.shixun.meetingroom.exception.BusinessException;
import com.shixun.meetingroom.mapper.EquipmentMapper;
import com.shixun.meetingroom.mapper.MeetingRoomMapper;
import com.shixun.meetingroom.mapper.RoomBookingMapper;
import com.shixun.meetingroom.mapper.RoomEquipmentMapper;
import com.shixun.meetingroom.mapper.SysUserMapper;
import com.shixun.meetingroom.service.impl.MeetingRoomServiceImpl;
import com.shixun.meetingroom.vo.RoomAvailabilityVO;
import com.shixun.meetingroom.vo.RoomVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MeetingRoomServiceImplTest {

    private final MeetingRoomMapper meetingRoomMapper = mock(MeetingRoomMapper.class);
    private final SysUserMapper sysUserMapper = mock(SysUserMapper.class);
    private final RoomEquipmentMapper roomEquipmentMapper = mock(RoomEquipmentMapper.class);
    private final EquipmentMapper equipmentMapper = mock(EquipmentMapper.class);
    private final RoomBookingMapper roomBookingMapper = mock(RoomBookingMapper.class);

    private MeetingRoomServiceImpl meetingRoomService;

    @BeforeEach
    void setUp() {
        meetingRoomService = serviceAt("2026-07-18T02:00:00Z");
        when(roomEquipmentMapper.selectList(
                ArgumentMatchers.<Wrapper<RoomEquipment>>any())).thenReturn(List.of());
    }

    @Test
    void rejectsMaintenanceWhenFutureActiveBookingExists() {
        MeetingRoom room = existingRoom();
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(room);
        when(roomBookingMapper.countFutureActive(
                101L, LocalDate.of(2026, 7, 18), LocalTime.of(10, 0)
        )).thenReturn(1);
        RoomSaveRequest request = requestFrom(room);
        request.setStatus(RoomStatus.MAINTENANCE);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> meetingRoomService.updateRoom(101L, request));

        assertEquals("存在未结束的预约，不能停用或维护会议室", exception.getMessage());
        InOrder order = inOrder(meetingRoomMapper, roomBookingMapper);
        order.verify(meetingRoomMapper).selectByIdForUpdate(101L);
        order.verify(roomBookingMapper).countFutureActive(
                101L, LocalDate.of(2026, 7, 18), LocalTime.of(10, 0));
        verify(meetingRoomMapper, never()).updateById(any(MeetingRoom.class));
    }

    @Test
    void rejectsCapacityReductionBelowFutureAttendees() {
        MeetingRoom room = existingRoom();
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(room);
        when(roomBookingMapper.countFutureActiveOverCapacity(
                101L, 8, LocalDate.of(2026, 7, 18), LocalTime.of(10, 0)
        )).thenReturn(1);
        RoomSaveRequest request = requestFrom(room);
        request.setCapacity(8);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> meetingRoomService.updateRoom(101L, request));

        assertEquals("存在参会人数超过新容量的未结束预约", exception.getMessage());
        InOrder order = inOrder(meetingRoomMapper, roomBookingMapper);
        order.verify(meetingRoomMapper).selectByIdForUpdate(101L);
        order.verify(roomBookingMapper).countFutureActiveOverCapacity(
                101L, 8, LocalDate.of(2026, 7, 18), LocalTime.of(10, 0));
        verify(meetingRoomMapper, never()).updateById(any(MeetingRoom.class));
    }

    @Test
    void allowsMetadataOnlyUpdate() {
        MeetingRoom room = existingRoom();
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(room);
        when(meetingRoomMapper.updateById(any(MeetingRoom.class))).thenReturn(1);
        RoomSaveRequest request = requestFrom(room);
        request.setRoomName("明德楼 A201（更新）");
        request.setLocation("明德楼二层西侧");

        RoomVO result = meetingRoomService.updateRoom(101L, request);

        assertEquals("明德楼 A201（更新）", result.getRoomName());
        verify(roomBookingMapper, never()).countFutureActive(any(), any(), any());
        verify(roomBookingMapper, never()).countFutureActiveOverCapacity(any(), any(), any(), any());
        verify(meetingRoomMapper).updateById(room);
    }

    @Test
    void deleteRejectsFutureActiveBooking() {
        when(meetingRoomMapper.selectByIdForUpdate(101L)).thenReturn(existingRoom());
        when(roomBookingMapper.countFutureActive(
                101L, LocalDate.of(2026, 7, 18), LocalTime.of(10, 0)
        )).thenReturn(1);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> meetingRoomService.deleteRoom(101L));

        assertEquals("存在未结束的预约，不能删除会议室", exception.getMessage());
        InOrder order = inOrder(meetingRoomMapper, roomBookingMapper);
        order.verify(meetingRoomMapper).selectByIdForUpdate(101L);
        order.verify(roomBookingMapper).countFutureActive(
                101L, LocalDate.of(2026, 7, 18), LocalTime.of(10, 0));
        verify(meetingRoomMapper, never()).deleteById(101L);
    }

    @Test
    void listBuildingsReturnsMapperValues() {
        when(meetingRoomMapper.selectBuildings()).thenReturn(List.of("明德楼", "求是楼"));

        assertEquals(List.of("明德楼", "求是楼"), meetingRoomService.listBuildings());
    }

    @Test
    void availabilityDefaultsToPolicyDate() {
        meetingRoomService = serviceAt("2030-01-02T01:00:00Z");
        when(meetingRoomMapper.selectById(101L)).thenReturn(existingRoom());
        when(roomBookingMapper.selectList(
                ArgumentMatchers.<Wrapper<RoomBooking>>any())).thenReturn(List.of());

        RoomAvailabilityVO result = meetingRoomService.availability(101L, null);

        assertEquals(LocalDate.of(2030, 1, 2), result.getBookingDate());
    }

    private MeetingRoomServiceImpl serviceAt(String instant) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneId.of("Asia/Shanghai"));
        return new MeetingRoomServiceImpl(
                meetingRoomMapper,
                sysUserMapper,
                roomEquipmentMapper,
                equipmentMapper,
                roomBookingMapper,
                new BookingPolicy(clock)
        );
    }

    private MeetingRoom existingRoom() {
        MeetingRoom room = new MeetingRoom();
        room.setId(101L);
        room.setRoomName("明德楼 A201");
        room.setBuilding("明德楼");
        room.setFloorNo(2);
        room.setCapacity(20);
        room.setStatus(RoomStatus.AVAILABLE);
        room.setLocation("明德楼二层东侧");
        room.setDeleted(0);
        return room;
    }

    private RoomSaveRequest requestFrom(MeetingRoom room) {
        RoomSaveRequest request = new RoomSaveRequest();
        request.setRoomName(room.getRoomName());
        request.setBuilding(room.getBuilding());
        request.setFloorNo(room.getFloorNo());
        request.setCapacity(room.getCapacity());
        request.setManagerId(room.getManagerId());
        request.setStatus(room.getStatus());
        request.setLocation(room.getLocation());
        request.setDescription(room.getDescription());
        request.setCoverUrl(room.getCoverUrl());
        return request;
    }
}

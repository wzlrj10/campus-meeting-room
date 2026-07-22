package com.shixun.meetingroom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.constant.BookingStatus;
import com.shixun.meetingroom.constant.RoomStatus;
import com.shixun.meetingroom.dto.RoomQuery;
import com.shixun.meetingroom.dto.RoomSaveRequest;
import com.shixun.meetingroom.entity.Equipment;
import com.shixun.meetingroom.entity.MeetingRoom;
import com.shixun.meetingroom.entity.RoomEquipment;
import com.shixun.meetingroom.entity.RoomBooking;
import com.shixun.meetingroom.entity.SysUser;
import com.shixun.meetingroom.exception.BusinessException;
import com.shixun.meetingroom.mapper.EquipmentMapper;
import com.shixun.meetingroom.mapper.MeetingRoomMapper;
import com.shixun.meetingroom.mapper.RoomBookingMapper;
import com.shixun.meetingroom.mapper.RoomEquipmentMapper;
import com.shixun.meetingroom.mapper.SysUserMapper;
import com.shixun.meetingroom.service.BookingPolicy;
import com.shixun.meetingroom.service.MeetingRoomService;
import com.shixun.meetingroom.vo.RoomAvailabilityVO;
import com.shixun.meetingroom.vo.RoomVO;
import com.shixun.meetingroom.vo.TimeSlotVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MeetingRoomServiceImpl implements MeetingRoomService {

    private final MeetingRoomMapper meetingRoomMapper;
    private final SysUserMapper sysUserMapper;
    private final RoomEquipmentMapper roomEquipmentMapper;
    private final EquipmentMapper equipmentMapper;
    private final RoomBookingMapper roomBookingMapper;
    private final BookingPolicy bookingPolicy;

    @Override
    public PageResult<RoomVO> pageRooms(RoomQuery query) {
        Page<MeetingRoom> page = meetingRoomMapper.selectPage(new Page<>(query.getCurrent(), query.getSize()),
                new LambdaQueryWrapper<MeetingRoom>()
                        .and(StringUtils.hasText(query.getKeyword()), wrapper -> wrapper
                                .like(MeetingRoom::getRoomName, query.getKeyword())
                                .or()
                                .like(MeetingRoom::getBuilding, query.getKeyword()))
                        .eq(StringUtils.hasText(query.getBuilding()), MeetingRoom::getBuilding, query.getBuilding())
                        .eq(StringUtils.hasText(query.getStatus()), MeetingRoom::getStatus, query.getStatus())
                        .ge(query.getMinCapacity() != null && query.getMinCapacity() > 0, MeetingRoom::getCapacity, query.getMinCapacity())
                        .eq(MeetingRoom::getDeleted, 0)
                        .orderByDesc(MeetingRoom::getCreateTime));
        List<RoomVO> records = page.getRecords().stream().map(this::toRoomVO).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public RoomVO getRoom(Long id) {
        MeetingRoom room = getExistingRoom(id);
        return toRoomVO(room);
    }

    @Override
    public RoomAvailabilityVO availability(Long id, LocalDate date) {
        MeetingRoom room = getExistingRoom(id);
        LocalDate bookingDate = date == null ? bookingPolicy.today() : date;
        RoomAvailabilityVO vo = new RoomAvailabilityVO();
        vo.setRoomId(room.getId());
        vo.setBookingDate(bookingDate);

        List<RoomBooking> bookings = roomBookingMapper.selectList(new LambdaQueryWrapper<RoomBooking>()
                .eq(RoomBooking::getRoomId, room.getId())
                .eq(RoomBooking::getBookingDate, bookingDate)
                .in(RoomBooking::getStatus, BookingStatus.PENDING, BookingStatus.APPROVED)
                .eq(RoomBooking::getDeleted, 0)
                .orderByAsc(RoomBooking::getStartTime));
        List<TimeSlotVO> occupiedSlots = bookings.stream()
                .map(booking -> new TimeSlotVO(booking.getStartTime(), booking.getEndTime()))
                .toList();
        vo.setOccupiedSlots(occupiedSlots);
        vo.setFreeSlots(RoomStatus.AVAILABLE.equals(room.getStatus()) ? calculateFreeSlots(occupiedSlots) : List.of());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoomVO createRoom(RoomSaveRequest request) {
        MeetingRoom room = new MeetingRoom();
        fillRoom(room, request);
        room.setDeleted(0);
        meetingRoomMapper.insert(room);
        return toRoomVO(room);
    }

    @Override
    public List<String> listBuildings() {
        return meetingRoomMapper.selectBuildings();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoomVO updateRoom(Long id, RoomSaveRequest request) {
        MeetingRoom room = getLockedRoom(id);
        LocalDateTime now = bookingPolicy.now();
        String requestedStatus = StringUtils.hasText(request.getStatus())
                ? request.getStatus()
                : RoomStatus.AVAILABLE;
        if (!Objects.equals(room.getStatus(), requestedStatus)
                && !RoomStatus.AVAILABLE.equals(requestedStatus)
                && roomBookingMapper.countFutureActive(
                        room.getId(), now.toLocalDate(), now.toLocalTime()) > 0) {
            throw new BusinessException("存在未结束的预约，不能停用或维护会议室");
        }
        if (request.getCapacity() < room.getCapacity()
                && roomBookingMapper.countFutureActiveOverCapacity(
                        room.getId(), request.getCapacity(),
                        now.toLocalDate(), now.toLocalTime()) > 0) {
            throw new BusinessException("存在参会人数超过新容量的未结束预约");
        }
        fillRoom(room, request);
        meetingRoomMapper.updateById(room);
        return toRoomVO(room);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoom(Long id) {
        MeetingRoom room = getLockedRoom(id);
        LocalDateTime now = bookingPolicy.now();
        if (roomBookingMapper.countFutureActive(
                room.getId(), now.toLocalDate(), now.toLocalTime()) > 0) {
            throw new BusinessException("存在未结束的预约，不能删除会议室");
        }
        meetingRoomMapper.deleteById(id);
    }

    private MeetingRoom getExistingRoom(Long id) {
        MeetingRoom room = meetingRoomMapper.selectById(id);
        if (room == null || Objects.equals(room.getDeleted(), 1)) {
            throw new BusinessException("会议室不存在");
        }
        return room;
    }

    private MeetingRoom getLockedRoom(Long id) {
        MeetingRoom room = meetingRoomMapper.selectByIdForUpdate(id);
        if (room == null || Objects.equals(room.getDeleted(), 1)) {
            throw new BusinessException("会议室不存在");
        }
        return room;
    }

    private void fillRoom(MeetingRoom room, RoomSaveRequest request) {
        room.setRoomName(request.getRoomName());
        room.setBuilding(request.getBuilding());
        room.setFloorNo(request.getFloorNo());
        room.setCapacity(request.getCapacity());
        room.setManagerId(request.getManagerId());
        room.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : RoomStatus.AVAILABLE);
        room.setLocation(request.getLocation());
        room.setDescription(request.getDescription());
        room.setCoverUrl(request.getCoverUrl());
    }

    private RoomVO toRoomVO(MeetingRoom room) {
        RoomVO vo = new RoomVO();
        vo.setId(room.getId());
        vo.setRoomName(room.getRoomName());
        vo.setBuilding(room.getBuilding());
        vo.setFloorNo(room.getFloorNo());
        vo.setCapacity(room.getCapacity());
        vo.setManagerId(room.getManagerId());
        vo.setStatus(room.getStatus());
        vo.setLocation(room.getLocation());
        vo.setDescription(room.getDescription());
        vo.setCoverUrl(room.getCoverUrl());
        vo.setCreateTime(room.getCreateTime());
        vo.setUpdateTime(room.getUpdateTime());
        if (room.getManagerId() != null) {
            SysUser manager = sysUserMapper.selectById(room.getManagerId());
            vo.setManagerName(manager == null ? null : manager.getRealName());
        }
        vo.setEquipmentNames(equipmentNames(room.getId()));
        return vo;
    }

    private List<String> equipmentNames(Long roomId) {
        List<RoomEquipment> relations = roomEquipmentMapper.selectList(new LambdaQueryWrapper<RoomEquipment>()
                .eq(RoomEquipment::getRoomId, roomId));
        if (relations.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = relations.stream().map(RoomEquipment::getEquipmentId).toList();
        Map<Long, String> nameMap = equipmentMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Equipment::getId, Equipment::getEquipmentName));
        return ids.stream().map(nameMap::get).filter(Objects::nonNull).toList();
    }

    private List<TimeSlotVO> calculateFreeSlots(List<TimeSlotVO> occupiedSlots) {
        LocalTime openAt = BookingPolicy.OPEN_AT;
        LocalTime closeAt = BookingPolicy.CLOSE_AT;
        LocalTime cursor = openAt;
        List<TimeSlotVO> freeSlots = new ArrayList<>();

        for (TimeSlotVO occupied : occupiedSlots) {
            LocalTime startTime = occupied.getStartTime().isBefore(openAt) ? openAt : occupied.getStartTime();
            LocalTime endTime = occupied.getEndTime().isAfter(closeAt) ? closeAt : occupied.getEndTime();
            if (startTime.isAfter(cursor)) {
                freeSlots.add(new TimeSlotVO(cursor, startTime));
            }
            if (endTime.isAfter(cursor)) {
                cursor = endTime;
            }
        }
        if (cursor.isBefore(closeAt)) {
            freeSlots.add(new TimeSlotVO(cursor, closeAt));
        }
        return freeSlots;
    }
}

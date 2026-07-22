package com.shixun.meetingroom.service;

import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.dto.RoomQuery;
import com.shixun.meetingroom.dto.RoomSaveRequest;
import com.shixun.meetingroom.vo.RoomAvailabilityVO;
import com.shixun.meetingroom.vo.RoomVO;

import java.time.LocalDate;
import java.util.List;

public interface MeetingRoomService {

    PageResult<RoomVO> pageRooms(RoomQuery query);

    RoomVO getRoom(Long id);

    RoomAvailabilityVO availability(Long id, LocalDate date);

    List<String> listBuildings();

    RoomVO createRoom(RoomSaveRequest request);

    RoomVO updateRoom(Long id, RoomSaveRequest request);

    void deleteRoom(Long id);
}

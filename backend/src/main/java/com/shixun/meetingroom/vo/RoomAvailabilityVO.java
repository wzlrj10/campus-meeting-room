package com.shixun.meetingroom.vo;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class RoomAvailabilityVO {

    private Long roomId;
    private LocalDate bookingDate;
    private List<TimeSlotVO> freeSlots;
    private List<TimeSlotVO> occupiedSlots;
}

package com.shixun.meetingroom.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TimeSlotVO {

    private LocalTime startTime;
    private LocalTime endTime;
}

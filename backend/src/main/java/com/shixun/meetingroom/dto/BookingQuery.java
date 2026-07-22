package com.shixun.meetingroom.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class BookingQuery {

    private String keyword;
    private String status;
    private LocalDate bookingDate;
    private Long roomId;
    private Long current = 1L;
    private Long size = 10L;
}

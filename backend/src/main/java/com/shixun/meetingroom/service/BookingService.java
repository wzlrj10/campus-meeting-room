package com.shixun.meetingroom.service;

import com.shixun.meetingroom.common.PageResult;
import com.shixun.meetingroom.dto.BookingCreateRequest;
import com.shixun.meetingroom.dto.BookingQuery;
import com.shixun.meetingroom.dto.BookingStatusRequest;
import com.shixun.meetingroom.vo.BookingVO;

import java.time.LocalDate;
import java.util.List;

public interface BookingService {

    BookingVO createBooking(BookingCreateRequest request);

    PageResult<BookingVO> pageMyBookings(BookingQuery query);

    PageResult<BookingVO> pageAllBookings(BookingQuery query);

    BookingVO getBooking(Long bookingId);

    List<BookingVO> listTodaySchedule(LocalDate date, Long applicantId);

    BookingVO updateStatus(Long bookingId, BookingStatusRequest request);

    void cancelBooking(Long bookingId);
}

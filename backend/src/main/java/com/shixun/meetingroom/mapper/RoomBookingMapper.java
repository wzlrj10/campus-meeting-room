package com.shixun.meetingroom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shixun.meetingroom.entity.RoomBooking;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public interface RoomBookingMapper extends BaseMapper<RoomBooking> {

    @Select("SELECT * FROM room_booking WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    RoomBooking selectByIdForUpdate(@Param("id") Long id);

    @Select("""
            SELECT COUNT(*)
            FROM room_booking
            WHERE room_id = #{roomId}
              AND booking_date = #{bookingDate}
              AND status IN ('PENDING', 'APPROVED')
              AND deleted = 0
              AND (#{excludeBookingId} IS NULL OR id <> #{excludeBookingId})
              AND start_time < #{endTime}
              AND end_time > #{startTime}
            """)
    int countConflict(@Param("roomId") Long roomId,
                      @Param("bookingDate") LocalDate bookingDate,
                      @Param("startTime") LocalTime startTime,
                      @Param("endTime") LocalTime endTime,
                      @Param("excludeBookingId") Long excludeBookingId);

    @Select("""
            SELECT COUNT(*)
            FROM room_booking
            WHERE room_id = #{roomId}
              AND status IN ('PENDING', 'APPROVED')
              AND deleted = 0
              AND (booking_date > #{today}
                   OR (booking_date = #{today} AND end_time > #{now}))
            """)
    int countFutureActive(@Param("roomId") Long roomId,
                          @Param("today") LocalDate today,
                          @Param("now") LocalTime now);

    @Select("""
            SELECT COUNT(*)
            FROM room_booking
            WHERE room_id = #{roomId}
              AND status IN ('PENDING', 'APPROVED')
              AND deleted = 0
              AND attendee_count > #{capacity}
              AND (booking_date > #{today}
                   OR (booking_date = #{today} AND end_time > #{now}))
            """)
    int countFutureActiveOverCapacity(@Param("roomId") Long roomId,
                                      @Param("capacity") Integer capacity,
                                      @Param("today") LocalDate today,
                                      @Param("now") LocalTime now);

    @Select("""
            SELECT *
            FROM room_booking
            WHERE deleted = 0
              AND status = 'APPROVED'
              AND (booking_date < #{today}
                   OR (booking_date = #{today} AND end_time <= #{now}))
            ORDER BY booking_date, start_time, id
            LIMIT #{limit}
            """)
    List<RoomBooking> selectExpiredApproved(@Param("today") LocalDate today,
                                            @Param("now") LocalTime now,
                                            @Param("limit") int limit);

    @Select("""
            SELECT *
            FROM room_booking
            WHERE deleted = 0
              AND status = 'APPROVED'
              AND booking_date = #{date}
              AND (#{applicantId} IS NULL OR applicant_id = #{applicantId})
            ORDER BY start_time, id
            """)
    List<RoomBooking> selectTodaySchedule(@Param("date") LocalDate date,
                                          @Param("applicantId") Long applicantId);

    @Update("""
            UPDATE room_booking
            SET status = #{newStatus},
                approver_id = #{approverId},
                approve_time = #{approveTime},
                approve_remark = #{remark},
                update_time = CURRENT_TIMESTAMP
            WHERE id = #{id}
              AND status = #{expectedStatus}
              AND deleted = 0
            """)
    int updateApprovalStatusIfCurrent(@Param("id") Long id,
                                      @Param("expectedStatus") String expectedStatus,
                                      @Param("newStatus") String newStatus,
                                      @Param("approverId") Long approverId,
                                      @Param("approveTime") LocalDateTime approveTime,
                                      @Param("remark") String remark);

    @Update("""
            UPDATE room_booking
            SET status = #{newStatus},
                update_time = CURRENT_TIMESTAMP
            WHERE id = #{id}
              AND status = #{expectedStatus}
              AND deleted = 0
            """)
    int updateStatusIfCurrent(@Param("id") Long id,
                              @Param("expectedStatus") String expectedStatus,
                              @Param("newStatus") String newStatus);
}

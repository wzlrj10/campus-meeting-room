package com.shixun.meetingroom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shixun.meetingroom.entity.MeetingRoom;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface MeetingRoomMapper extends BaseMapper<MeetingRoom> {

    @Select("SELECT * FROM meeting_room WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    MeetingRoom selectByIdForUpdate(@Param("id") Long id);

    @Select("""
            SELECT DISTINCT building
            FROM meeting_room
            WHERE deleted = 0
              AND building IS NOT NULL
              AND TRIM(building) <> ''
            ORDER BY building
            """)
    List<String> selectBuildings();
}

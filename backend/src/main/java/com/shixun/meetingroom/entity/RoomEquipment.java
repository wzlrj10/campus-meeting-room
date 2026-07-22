package com.shixun.meetingroom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("room_equipment")
public class RoomEquipment {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long roomId;
    private Long equipmentId;
    private Integer quantity;
    private LocalDateTime createTime;
}

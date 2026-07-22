package com.shixun.meetingroom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("operation_log")
public class OperationLogEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long operatorId;
    private String operatorName;
    private String moduleName;
    private String actionName;
    private String requestMethod;
    private String requestUri;
    private String requestIp;
    private String targetType;
    private Long targetId;
    private String resultStatus;
    private String errorMessage;
    private Integer costMs;
    private LocalDateTime createTime;
}

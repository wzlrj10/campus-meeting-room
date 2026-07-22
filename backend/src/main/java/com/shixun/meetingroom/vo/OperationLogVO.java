package com.shixun.meetingroom.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OperationLogVO {

    private Long id;
    private String operatorName;
    private String moduleName;
    private String actionName;
    private String requestMethod;
    private String requestUri;
    private String resultStatus;
    private Integer costMs;
    private LocalDateTime createTime;
}

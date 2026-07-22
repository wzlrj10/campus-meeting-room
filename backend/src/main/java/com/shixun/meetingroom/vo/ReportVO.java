package com.shixun.meetingroom.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
public class ReportVO {

    private List<NameValue> roomUsage;
    private List<NameValue> statusDistribution;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NameValue {
        private String name;
        private Long value;
    }
}

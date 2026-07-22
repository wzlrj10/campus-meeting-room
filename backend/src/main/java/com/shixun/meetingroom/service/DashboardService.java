package com.shixun.meetingroom.service;

import com.shixun.meetingroom.vo.DashboardVO;
import com.shixun.meetingroom.vo.OperationLogVO;
import com.shixun.meetingroom.vo.ReportVO;

import java.util.List;

public interface DashboardService {

    DashboardVO dashboard();

    ReportVO reports();

    List<OperationLogVO> recentLogs(Integer limit);
}

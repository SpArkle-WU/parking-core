package cn.parkops.agent.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SessionSummaryServiceTest {
    @Test
    void parsesBoundedTitleAndSummary() {
        String[] result = SessionSummaryService.parse(
                "标题：云泊车库设备状态\n摘要：用户查询了车库设备，结果包含在线网关和故障烟感控制器。",
                "fallback");

        assertEquals("云泊车库设备状态", result[0]);
        assertEquals("用户查询了车库设备，结果包含在线网关和故障烟感控制器。", result[1]);
    }

    @Test
    void fallsBackWhenModelReturnsEmptyContent() {
        String[] result = SessionSummaryService.parse("", "查询授权车库");

        assertEquals("查询授权车库", result[0]);
        assertEquals("会话概括暂不可用", result[1]);
    }
}

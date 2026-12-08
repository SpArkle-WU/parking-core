package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.OperationsDailyReport;
import cn.wolfcode.business.mapper.OperationsDailyReportMapper;
import cn.wolfcode.business.security.GarageAccess;
import cn.wolfcode.common.utils.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

@Service
public class OperationsDailyReportService {
    private final OperationsDailyReportMapper mapper;
    private final GarageAccess garageAccess;
    private final ObjectMapper objectMapper;

    public OperationsDailyReportService(OperationsDailyReportMapper mapper, GarageAccess garageAccess,
                                        ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.garageAccess = garageAccess;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public OperationsDailyReport save(Long garageId, LocalDate date, String garageName, JsonNode facts,
                                      String reportContent, LocalDateTime observedAt, String generatedBy) {
        if (garageId == null || garageId <= 0) throw new IllegalArgumentException("车库ID必须为正数");
        if (date == null) throw new IllegalArgumentException("统计日期不能为空");
        if (reportContent == null || reportContent.trim().isEmpty()) throw new IllegalArgumentException("日报内容不能为空");
        garageAccess.require(garageId);
        OperationsDailyReport value = mapper.selectOne(new LambdaQueryWrapper<OperationsDailyReport>()
                .eq(OperationsDailyReport::getGarageId, garageId)
                .eq(OperationsDailyReport::getStatisticDate, date)
                .last("LIMIT 1"));
        if (value == null) {
            value = new OperationsDailyReport();
            value.setGarageId(garageId);
            value.setStatisticDate(date);
            value.setCreateBy(SecurityUtils.getUsername());
            value.setCreateTime(new Date());
        }
        value.setGarageName(garageName);
        value.setFactsJson(facts == null ? "{}" : facts.toString());
        value.setReportContent(reportContent.trim());
        value.setObservedAt(observedAt == null ? LocalDateTime.now() : observedAt);
        value.setGeneratedBy(generatedBy == null || generatedBy.trim().isEmpty() ? "agent" : generatedBy.trim());
        value.setUpdateBy(SecurityUtils.getUsername());
        value.setUpdateTime(new Date());
        if (value.getId() == null) mapper.insert(value); else mapper.updateById(value);
        return value;
    }

    public List<OperationsDailyReport> list(Long garageId, LocalDate date) {
        if (garageId != null && garageId > 0) garageAccess.require(garageId);
        LambdaQueryWrapper<OperationsDailyReport> wrapper = new LambdaQueryWrapper<>();
        if (garageId != null && garageId > 0) wrapper.eq(OperationsDailyReport::getGarageId, garageId);
        if (date != null) wrapper.eq(OperationsDailyReport::getStatisticDate, date);
        return mapper.selectList(wrapper.orderByDesc(OperationsDailyReport::getStatisticDate)
                .orderByDesc(OperationsDailyReport::getId));
    }

    public OperationsDailyReport detail(Long id) {
        if (id == null || id <= 0) throw new IllegalArgumentException("日报ID必须为正数");
        OperationsDailyReport value = mapper.selectById(id);
        if (value == null) throw new IllegalArgumentException("运营日报不存在");
        garageAccess.require(value.getGarageId());
        return value;
    }

    public JsonNode facts(OperationsDailyReport report) {
        try { return objectMapper.readTree(report.getFactsJson()); }
        catch (Exception error) { return objectMapper.createObjectNode(); }
    }
}

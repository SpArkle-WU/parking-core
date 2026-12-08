package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.dto.OperationsDailySummary;
import cn.wolfcode.business.mapper.*;
import cn.wolfcode.business.security.GarageAccess;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

/** Builds the facts used by the daily report without asking an LLM to calculate counts. */
@Service
public class OperationsDailySummaryService {
    private final GarageAccess garageAccess;
    private final BusParkingGarageMapper garages;
    private final BusParkingOrderMapper orders;
    private final BusParkingRecordMapper records;
    private final BusParkingSpotMapper spots;
    private final BusDeviceMapper devices;
    private final AlarmEventMapper alarms;
    private final BusInspectionOrderMapper inspections;
    private final RevenueOperationsService revenue;

    public OperationsDailySummaryService(GarageAccess garageAccess, BusParkingGarageMapper garages,
                                         BusParkingOrderMapper orders, BusParkingRecordMapper records,
                                         BusParkingSpotMapper spots, BusDeviceMapper devices,
                                         AlarmEventMapper alarms, BusInspectionOrderMapper inspections,
                                         RevenueOperationsService revenue) {
        this.garageAccess = garageAccess;
        this.garages = garages;
        this.orders = orders;
        this.records = records;
        this.spots = spots;
        this.devices = devices;
        this.alarms = alarms;
        this.inspections = inspections;
        this.revenue = revenue;
    }

    public OperationsDailySummary summarize(Long garageId, LocalDate date) {
        if (garageId == null || garageId <= 0) throw new IllegalArgumentException("车库ID必须为正数");
        if (date == null) throw new IllegalArgumentException("统计日期不能为空");
        garageAccess.require(garageId);
        BusParkingGarage garage = garages.selectById(garageId);
        if (garage == null) throw new IllegalArgumentException("车库不存在");

        Date start = dateStart(date);
        Date end = dateStart(date.plusDays(1));
        OperationsDailySummary result = new OperationsDailySummary();
        result.setGarageId(garageId);
        result.setGarageName(garage.getGarageName());
        result.setStatisticDate(date);
        result.setObservedAt(LocalDateTime.now());
        result.setParkingOrderCount(orders.selectCount(new LambdaQueryWrapper<BusParkingOrder>()
                .eq(BusParkingOrder::getGarageId, garageId).ge(BusParkingOrder::getEntryTime, start)
                .lt(BusParkingOrder::getEntryTime, end)));
        result.setEntryVehicleCount(records.selectCount(new LambdaQueryWrapper<BusParkingRecord>()
                .eq(BusParkingRecord::getGarageId, garageId).eq(BusParkingRecord::getRecordType, BusParkingRecord.TYPE_ENTRY)
                .ge(BusParkingRecord::getCaptureTime, start).lt(BusParkingRecord::getCaptureTime, end)));
        result.setExitVehicleCount(records.selectCount(new LambdaQueryWrapper<BusParkingRecord>()
                .eq(BusParkingRecord::getGarageId, garageId).eq(BusParkingRecord::getRecordType, BusParkingRecord.TYPE_EXIT)
                .ge(BusParkingRecord::getCaptureTime, start).lt(BusParkingRecord::getCaptureTime, end)));
        result.setTotalSpotCount(spots.selectCount(new LambdaQueryWrapper<BusParkingSpot>()
                .eq(BusParkingSpot::getGarageId, garageId)));
        result.setOccupiedSpotCount(spots.selectCount(new LambdaQueryWrapper<BusParkingSpot>()
                .eq(BusParkingSpot::getGarageId, garageId).eq(BusParkingSpot::getStatus, BusParkingSpot.STATUS_OCCUPIED)));
        result.setAvailableSpotCount(spots.selectCount(new LambdaQueryWrapper<BusParkingSpot>()
                .eq(BusParkingSpot::getGarageId, garageId).eq(BusParkingSpot::getStatus, BusParkingSpot.STATUS_FREE)));
        result.setMaintenanceSpotCount(spots.selectCount(new LambdaQueryWrapper<BusParkingSpot>()
                .eq(BusParkingSpot::getGarageId, garageId).eq(BusParkingSpot::getStatus, BusParkingSpot.STATUS_MAINTENANCE)));
        result.setReservedSpotCount(spots.selectCount(new LambdaQueryWrapper<BusParkingSpot>()
                .eq(BusParkingSpot::getGarageId, garageId).eq(BusParkingSpot::getStatus, BusParkingSpot.STATUS_RESERVED)));
        result.setActiveAlarmCount(alarms.selectCount(new LambdaQueryWrapper<AlarmEvent>()
                .eq(AlarmEvent::getGarageId, garageId).eq(AlarmEvent::getStatus, "ACTIVE")));
        result.setNewAlarmCount(alarms.selectCount(new LambdaQueryWrapper<AlarmEvent>()
                .eq(AlarmEvent::getGarageId, garageId).ge(AlarmEvent::getFirstTime, start)
                .lt(AlarmEvent::getFirstTime, end)));
        result.setRecoveredAlarmCount(alarms.selectCount(new LambdaQueryWrapper<AlarmEvent>()
                .eq(AlarmEvent::getGarageId, garageId).ge(AlarmEvent::getRecoveredTime, start)
                .lt(AlarmEvent::getRecoveredTime, end)));
        result.setInspectionOrderCount(inspections.selectCount(new LambdaQueryWrapper<BusInspectionOrder>()
                .eq(BusInspectionOrder::getGarageId, garageId).ge(BusInspectionOrder::getCreateTime, start)
                .lt(BusInspectionOrder::getCreateTime, end)));
        result.setPendingInspectionCount(inspections.selectCount(new LambdaQueryWrapper<BusInspectionOrder>()
                .eq(BusInspectionOrder::getGarageId, garageId).eq(BusInspectionOrder::getStatus, BusInspectionOrder.STATUS_INIT)));
        result.setInProgressInspectionCount(inspections.selectCount(new LambdaQueryWrapper<BusInspectionOrder>()
                .eq(BusInspectionOrder::getGarageId, garageId).eq(BusInspectionOrder::getStatus, BusInspectionOrder.STATUS_IN_PROGRESS)));
        result.setNormalDeviceCount(devices.selectCount(new LambdaQueryWrapper<BusDevice>()
                .eq(BusDevice::getGarageId, garageId).eq(BusDevice::getStatus, BusDevice.STATUS_NORMAL)));
        result.setAbnormalDeviceCount(devices.selectCount(new LambdaQueryWrapper<BusDevice>()
                .eq(BusDevice::getGarageId, garageId).ne(BusDevice::getStatus, BusDevice.STATUS_NORMAL)));
        result.setTotalDeviceCount(result.getNormalDeviceCount() + result.getAbnormalDeviceCount());
        OperationsDailySummaryRevenue(result, revenue.overview(garageId, date, date));
        return result;
    }

    private static void OperationsDailySummaryRevenue(OperationsDailySummary target, cn.wolfcode.business.dto.RevenueOverview revenue) {
        target.setReceivableAmount(revenue.getReceivableAmount());
        target.setPaidAmount(revenue.getPaidAmount());
        target.setRefundedAmount(revenue.getRefundedAmount());
        target.setPaidOrderCount(revenue.getPaidOrderCount());
        target.setUnpaidCompletedCount(revenue.getUnpaidCompletedCount());
        target.setAveragePaidOrderAmount(revenue.getAveragePaidOrderAmount());
    }

    private static Date dateStart(LocalDate date) {
        return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}

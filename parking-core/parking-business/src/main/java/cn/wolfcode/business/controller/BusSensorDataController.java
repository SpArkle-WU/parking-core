package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusSensorData;
import cn.wolfcode.business.service.IBusSensorDataService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/business/sensorData")
public class BusSensorDataController extends BaseController {

    @Autowired
    private IBusSensorDataService busSensorDataService;

    @PreAuthorize("@ss.hasPermi('business:sensorData:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusSensorData sensorData) {
        startPage();
        List<BusSensorData> list = busSensorDataService.selectDataList(sensorData);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('business:sensorData:alarm')")
    @GetMapping("/alarm/{garageId}")
    public AjaxResult alarmList(@PathVariable Long garageId) {
        return AjaxResult.success(busSensorDataService.selectAlarmList(garageId));
    }
}

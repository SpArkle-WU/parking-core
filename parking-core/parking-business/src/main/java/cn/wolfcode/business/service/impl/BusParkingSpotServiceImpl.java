package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.constant.ParkingCacheConstants;
import cn.wolfcode.business.domain.BusParkingSpot;
import cn.wolfcode.business.mapper.BusParkingSpotMapper;
import cn.wolfcode.business.service.IBusParkingSpotService;
import cn.wolfcode.business.websocket.ParkingWebSocketServer;
import cn.wolfcode.common.core.redis.RedisCache;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.wolfcode.business.security.GarageScopedService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional
public class BusParkingSpotServiceImpl extends GarageScopedService<BusParkingSpotMapper, BusParkingSpot>
        implements IBusParkingSpotService {

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private BusParkingSpotMapper busParkingSpotMapper;

    @Override
    public List<BusParkingSpot> selectSpotList(BusParkingSpot spot) {
        LambdaQueryWrapper<BusParkingSpot> wrapper = new LambdaQueryWrapper<>();
        if (spot.getGarageId() != null) {
            wrapper.eq(BusParkingSpot::getGarageId, spot.getGarageId());
        }
        if (spot.getAreaId() != null) {
            wrapper.eq(BusParkingSpot::getAreaId, spot.getAreaId());
        }
        if (StringUtils.isNotEmpty(spot.getSpotCode())) {
            wrapper.like(BusParkingSpot::getSpotCode, spot.getSpotCode());
        }
        if (StringUtils.isNotEmpty(spot.getStatus())) {
            wrapper.eq(BusParkingSpot::getStatus, spot.getStatus());
        }
        if (StringUtils.isNotEmpty(spot.getSpotType())) {
            wrapper.eq(BusParkingSpot::getSpotType, spot.getSpotType());
        }
        if (StringUtils.isNotEmpty(spot.getPlateNo())) {
            wrapper.like(BusParkingSpot::getPlateNo, spot.getPlateNo());
        }
        wrapper.orderByAsc(BusParkingSpot::getSpotCode);
        return list(wrapper);
    }

    @Override
    public Map<String, Object> getGarageAvailableCount(Long garageId) {
        garageAccess.require(garageId);
        String cacheKey = ParkingCacheConstants.AVAILABLE_SPOTS_KEY + garageId;
        Map<String, Object> result = redisCache.getCacheObject(cacheKey);
        if (result != null) {
            return result;
        }
        LambdaQueryWrapper<BusParkingSpot> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BusParkingSpot::getGarageId, garageId);
        List<BusParkingSpot> allSpots = list(wrapper);

        Map<String, Object> data = new HashMap<>();
        int total = allSpots.size();
        int available = 0;
        int occupied = 0;
        int maintenance = 0;
        int reserved = 0;

        Map<String, Integer> areaCount = new HashMap<>();

        for (BusParkingSpot spot : allSpots) {
            switch (spot.getStatus() != null ? spot.getStatus() : "0") {
                case BusParkingSpot.STATUS_FREE:
                    available++;
                    break;
                case BusParkingSpot.STATUS_OCCUPIED:
                    occupied++;
                    break;
                case BusParkingSpot.STATUS_MAINTENANCE:
                    maintenance++;
                    break;
                case BusParkingSpot.STATUS_RESERVED:
                    reserved++;
                    break;
            }
            String areaKey = spot.getAreaId() != null ? "area_" + spot.getAreaId() : "unknown";
            areaCount.merge(areaKey, 0, (old, newVal) -> old);
            if (BusParkingSpot.STATUS_FREE.equals(spot.getStatus())) {
                areaCount.merge(areaKey, 1, Integer::sum);
            }
        }

        data.put("total", total);
        data.put("available", available);
        data.put("occupied", occupied);
        data.put("maintenance", maintenance);
        data.put("reserved", reserved);
        data.put("areaAvailable", areaCount);

        redisCache.setCacheObject(cacheKey, data, 30, java.util.concurrent.TimeUnit.SECONDS);
        return data;
    }

    @Override
    public void updateSpotStatus(Long spotId, String status, String plateNo) {
        updateSpotStatus(spotId, status, plateNo, SecurityUtils.getUsername());
    }

    @Override
    public void updateSpotStatus(Long spotId, String status, String plateNo, String operator) {
        if (!BusParkingSpot.STATUS_FREE.equals(status)
                && !BusParkingSpot.STATUS_OCCUPIED.equals(status)
                && !BusParkingSpot.STATUS_MAINTENANCE.equals(status)
                && !BusParkingSpot.STATUS_RESERVED.equals(status)) {
            throw new IllegalArgumentException("非法车位状态: " + status);
        }
        BusParkingSpot spot = busParkingSpotMapper.selectById(spotId);
        if (spot == null) {
            throw new IllegalArgumentException("车位不存在: " + spotId);
        }
        garageAccess.require(spot.getGarageId());
        spot.setStatus(status);
        if (BusParkingSpot.STATUS_OCCUPIED.equals(status)) {
            spot.setPlateNo(plateNo);
            spot.setEntryTime(new Date());
        } else {
            spot.setPlateNo(null);
            spot.setEntryTime(null);
        }
        spot.setUpdateBy(operator);
        spot.setUpdateTime(new Date());
        busParkingSpotMapper.updateById(spot);

        redisCache.deleteObject(ParkingCacheConstants.AVAILABLE_SPOTS_KEY + spot.getGarageId());

        ParkingWebSocketServer.sendSpotStatusChange(spot);

        Map<String, Object> countData = getGarageAvailableCount(spot.getGarageId());
        ParkingWebSocketServer.sendAvailableCountChange(spot.getGarageId(), countData);
    }

    @Override
    public boolean save(BusParkingSpot spot) {
        if (spot.getCreateBy() == null) {
            spot.setCreateBy(SecurityUtils.getUsername());
        }
        if (spot.getCreateTime() == null) {
            spot.setCreateTime(new Date());
        }
        if (spot.getStatus() == null) {
            spot.setStatus(BusParkingSpot.STATUS_FREE);
        }
        boolean result = super.save(spot);
        redisCache.deleteObject(ParkingCacheConstants.AVAILABLE_SPOTS_KEY + spot.getGarageId());
        return result;
    }

    @Override
    public boolean updateById(BusParkingSpot spot) {
        spot.setUpdateBy(SecurityUtils.getUsername());
        spot.setUpdateTime(new Date());
        boolean result = super.updateById(spot);
        redisCache.deleteObject(ParkingCacheConstants.AVAILABLE_SPOTS_KEY + spot.getGarageId());
        ParkingWebSocketServer.sendSpotStatusChange(spot);
        return result;
    }

    @Override
    public boolean removeById(java.io.Serializable id) {
        BusParkingSpot spot = busParkingSpotMapper.selectById(id);
        if (spot == null) {
            return false;
        }
        boolean result = super.removeById(id);
        redisCache.deleteObject(ParkingCacheConstants.AVAILABLE_SPOTS_KEY + spot.getGarageId());
        return result;
    }
}

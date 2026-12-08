package cn.wolfcode.business.config;
import cn.wolfcode.business.domain.BusSensor;
import cn.wolfcode.business.mapper.BusSensorMapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import java.util.Date;

@Configuration
@EnableScheduling
public class SensorHealthScheduler {
    private final BusSensorMapper sensors;
    public SensorHealthScheduler(BusSensorMapper sensors) { this.sensors=sensors; }
    @Scheduled(fixedDelay = 60000, initialDelay = 60000)
    public void markOffline() {
        sensors.update(null, new LambdaUpdateWrapper<BusSensor>()
                .eq(BusSensor::getStatus, BusSensor.STATUS_ONLINE)
                .and(q -> q.lt(BusSensor::getLastReportTime, new Date(System.currentTimeMillis()-300000))
                        .or().isNull(BusSensor::getLastReportTime))
                .set(BusSensor::getStatus, BusSensor.STATUS_OFFLINE));
    }
}

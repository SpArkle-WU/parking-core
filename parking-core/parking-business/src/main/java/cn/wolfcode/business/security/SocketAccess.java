package cn.wolfcode.business.security;

import cn.wolfcode.common.core.domain.model.LoginUser;
import cn.wolfcode.common.core.redis.RedisCache;
import cn.wolfcode.common.utils.SecurityUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
public class SocketAccess {
    private final StringRedisTemplate tickets;
    private final RedisCache cache;
    private final GarageAccess garages;
    public SocketAccess(StringRedisTemplate tickets, RedisCache cache, GarageAccess garages) {
        this.tickets=tickets; this.cache=cache; this.garages=garages;
    }
    public String issue() {
        String ticket=UUID.randomUUID().toString();
        tickets.opsForValue().set("parking:ws:"+ticket, SecurityUtils.getLoginUser().getToken(), 30, TimeUnit.SECONDS);
        return ticket;
    }
    public String consume(String ticket) {
        if (ticket == null || ticket.length() > 64) return null;
        return tickets.execute(new DefaultRedisScript<>(
                "local v=redis.call('GET',KEYS[1]); redis.call('DEL',KEYS[1]); return v", String.class),
                Collections.singletonList("parking:ws:"+ticket));
    }
    public boolean allowed(String loginToken, Long garageId, String type) {
        if (loginToken == null) return false;
        LoginUser user=cache.getCacheObject("login_tokens:"+loginToken);
        if (user == null || !garages.canAccess(user.getUserId(), garageId)) return false;
        String permission="sensorAlarm".equals(type) ? "business:sensorData:alarm" : "business:parkingSpot:list";
        return user.getPermissions()!=null && (user.getPermissions().contains("*:*:*") || user.getPermissions().contains(permission));
    }
}

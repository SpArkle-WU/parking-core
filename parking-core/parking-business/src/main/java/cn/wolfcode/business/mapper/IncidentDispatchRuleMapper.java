package cn.wolfcode.business.mapper;

import cn.wolfcode.business.domain.IncidentDispatchRule;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface IncidentDispatchRuleMapper extends BaseMapper<IncidentDispatchRule> {
    @Select("SELECT r.* FROM ops_incident_dispatch_rule r " +
            "JOIN sys_user u ON u.user_id=r.assignee_id AND u.status='0' AND u.del_flag='0' " +
            "LEFT JOIN sys_user_garage ug ON ug.user_id=u.user_id AND ug.garage_id=r.garage_id " +
            "WHERE r.enabled=1 AND r.garage_id=#{garageId} AND r.incident_type=#{incidentType} " +
            "AND (r.level=#{level} OR r.level='*') AND (u.user_id=1 OR ug.garage_id IS NOT NULL) " +
            "ORDER BY CASE WHEN r.level=#{level} THEN 0 ELSE 1 END, r.priority, r.id LIMIT 1")
    IncidentDispatchRule findBest(@Param("garageId") Long garageId,
                                  @Param("incidentType") String incidentType,
                                  @Param("level") String level);
}

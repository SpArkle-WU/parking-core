package cn.wolfcode.business.mapper;

import cn.wolfcode.business.domain.IncidentSlaPolicy;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface IncidentSlaPolicyMapper extends BaseMapper<IncidentSlaPolicy> {
    @Select("SELECT * FROM ops_sla_policy WHERE enabled=1 " +
            "AND incident_type=#{incidentType} AND (garage_scope_id=#{garageId} OR garage_scope_id=0) " +
            "AND (level=#{level} OR level='*') " +
            "ORDER BY CASE WHEN garage_scope_id=#{garageId} THEN 0 ELSE 1 END, " +
            "CASE WHEN level=#{level} THEN 0 ELSE 1 END, id LIMIT 1")
    IncidentSlaPolicy findBest(@Param("garageId") Long garageId,
                               @Param("incidentType") String incidentType,
                               @Param("level") String level);
}

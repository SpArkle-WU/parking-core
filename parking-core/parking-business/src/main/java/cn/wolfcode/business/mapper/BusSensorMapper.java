package cn.wolfcode.business.mapper;

import cn.wolfcode.business.domain.BusSensor;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BusSensorMapper extends BaseMapper<BusSensor> {
    @Select("SELECT * FROM bus_sensor WHERE id=#{id} AND is_delete='0' FOR UPDATE")
    BusSensor lockById(@Param("id") Long id);

    @Select("SELECT * FROM bus_sensor WHERE device_code=#{code} AND is_delete='0' FOR UPDATE")
    BusSensor lockByCode(@Param("code") String code);
}

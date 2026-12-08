package cn.wolfcode.business.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface GarageAccessMapper {
    @Select("SELECT COUNT(*) FROM sys_user_garage WHERE user_id=#{userId} AND garage_id=#{garageId}")
    int count(@Param("userId") Long userId, @Param("garageId") Long garageId);

    @Insert("INSERT IGNORE INTO sys_user_garage(user_id, garage_id) VALUES(#{userId}, #{garageId})")
    int grant(@Param("userId") Long userId, @Param("garageId") Long garageId);

    @Delete("DELETE FROM sys_user_garage WHERE user_id=#{userId} AND garage_id=#{garageId}")
    int revoke(@Param("userId") Long userId, @Param("garageId") Long garageId);
}

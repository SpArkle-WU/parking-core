package cn.wolfcode.business.domain;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 停车场实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_parking_garage")
public class BusParkingGarage implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("garage_name")
    private String garageName;

    @TableField("address")
    private String address;

    @TableField("total_spots")
    private Integer totalSpots;

    @TableField("longitude")
    private BigDecimal longitude;

    @TableField("latitude")
    private BigDecimal latitude;

    @TableField("status")
    private String status;

    @TableLogic(value = "0", delval = "1")
    @TableField("is_delete")
    private String isDelete;

    @TableField("create_by")
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    @TableField("update_by")
    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("update_time")
    private Date updateTime;

    @TableField("remark")
    private String remark;

    @TableField(exist = false)
    private Map<String, Object> params = new HashMap<>();

    @TableField(exist = false)
    private Integer availableSpots;
}

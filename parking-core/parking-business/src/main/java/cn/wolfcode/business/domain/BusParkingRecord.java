package cn.wolfcode.business.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/** Visual-recognition record for a vehicle entering or leaving a garage. */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_parking_record")
public class BusParkingRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String TYPE_ENTRY = "0";
    public static final String TYPE_EXIT = "1";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    @TableField("garage_id")
    private Long garageId;
    @TableField("plate_no")
    private String plateNo;
    @TableField("record_type")
    private String recordType;
    @TableField("spot_id")
    private Long spotId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("capture_time")
    private Date captureTime;
    @TableField("image_url")
    private String imageUrl;
    @TableField("confidence")
    private BigDecimal confidence;
    @TableLogic(value = "0", delval = "1")
    @TableField("is_delete")
    private String isDelete;
    @TableField("create_by")
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;
    @TableField("remark")
    private String remark;
    @TableField(exist = false)
    private Map<String, Object> params = new HashMap<>();
    @TableField(exist = false)
    private String searchBeginTime;
    @TableField(exist = false)
    private String searchEndTime;
}

package com.enterprise.exhibition.participation.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("participation")
public class Participation {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("enterprise_name")
    private String enterpriseName;

    @TableField("exhibition_name")
    private String exhibitionName;

    @TableField("booth_area")
    private String boothArea;

    @TableField("received_amount")
    private String receivedAmount;

    // @TableField("actual_received_amount")
    // private String actualReceivedAmount; // 临时注释，等数据库字段确认后再启用

    @TableField("payment_status")
    private String paymentStatus;

    private String status;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedTime;

    @TableLogic
    private Integer deleted;
}

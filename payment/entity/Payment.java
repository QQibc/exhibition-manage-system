package com.enterprise.exhibition.payment.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("payment")
public class Payment {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("enterprise_name")
    private String enterpriseName;

    @TableField("exhibition_name")
    private String exhibitionName;

    @TableField("receivable_amount")
    private BigDecimal receivableAmount;

    @TableField("received_amount")
    private BigDecimal receivedAmount;

    @TableField("completion_rate")
    private Integer completionRate;

    @TableField("payment_status")
    private String paymentStatus;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedTime;

    @TableLogic
    private Integer deleted;
}

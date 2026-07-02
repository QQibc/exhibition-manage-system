package com.enterprise.exhibition.venue.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 展会展位状态实体类
 * 记录每次展会的展位预约状态（动态数据）
 */
@Data
@TableName("exhibition_booth")
public class ExhibitionBooth {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 展会ID */
    @TableField("exhibition_id")
    private Long exhibitionId;

    /** 展位ID */
    @TableField("booth_id")
    private Long boothId;

    /** 状态：AVAILABLE-可预约/RESERVED-已预约待审核/SOLD-已售出 */
    private String status;

    /** 本次展会该展位价格（可覆盖基础价） */
    private BigDecimal price;

    /** 预约企业用户ID */
    @TableField("enterprise_id")
    private Long enterpriseId;

    /** 预约企业名称 */
    @TableField("enterprise_name")
    private String enterpriseName;

    /** 联系人 */
    @TableField("contact_person")
    private String contactPerson;

    /** 联系电话 */
    @TableField("contact_phone")
    private String contactPhone;

    /** 预约时间 */
    @TableField("reserved_time")
    private LocalDateTime reservedTime;

    /** 确认时间 */
    @TableField("confirmed_time")
    private LocalDateTime confirmedTime;

    /** 拒绝原因 */
    @TableField("reject_reason")
    private String rejectReason;

    /** 展位付款进度：DEPOSIT_RECEIVED-定金已收/BALANCE_PENDING-尾款待收/COMPLETED-已付清 */
    @TableField("payment_status")
    private String paymentStatus;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedTime;
}

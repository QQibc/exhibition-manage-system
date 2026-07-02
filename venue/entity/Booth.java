package com.enterprise.exhibition.venue.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 展位实体类
 * 存储每个场馆的固定展位信息
 */
@Data
@TableName("booth")
public class Booth {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属场馆ID */
    @TableField("venue_id")
    private Long venueId;

    /** 展位编号，如A01 */
    @TableField("booth_no")
    private String boothNo;

    /** 楼层 */
    private Integer floor;

    /** 行号（从1开始） */
    @TableField("row_num")
    private Integer rowNum;

    /** 列号（从1开始） */
    @TableField("col_num")
    private Integer colNum;

    /** 展位类型：GOLDEN-黄金位/NORMAL-普通位/CORNER-角位 */
    @TableField("booth_type")
    private String boothType;

    /** 面积（平方米） */
    private BigDecimal area;

    /** 基础价格（元） */
    @TableField("base_price")
    private BigDecimal basePrice;

    /** 是否靠近入口：0-否/1-是 */
    @TableField("near_entrance")
    private Integer nearEntrance;

    /** 是否靠近电梯：0-否/1-是 */
    @TableField("near_elevator")
    private Integer nearElevator;

    /** 是否靠近卫生间：0-否/1-是 */
    @TableField("near_restroom")
    private Integer nearRestroom;

    /** 展位描述 */
    private String description;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedTime;

    /** 逻辑删除标记 */
    @TableLogic
    private Integer deleted;
}

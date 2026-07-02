package com.enterprise.exhibition.venue.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 场馆实体类
 * 存储固定合作场馆的基本信息，包括布局配置
 */
@Data
@TableName("venue")
public class Venue {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 场馆名称 */
    private String name;

    /** 场馆类型：DOMESTIC-国内/OVERSEAS-国外 */
    private String type;

    /** 场馆地址 */
    private String address;

    /** 所在城市 */
    private String city;

    /** 国家 */
    private String country;

    /** 楼层数 */
    @TableField("floor_count")
    private Integer floorCount;

    /** 展位行数 */
    @TableField("row_count")
    private Integer rowCount;

    /** 展位列数 */
    @TableField("cols")
    private Integer cols;

    /** 入口位置：TOP/BOTTOM/LEFT/RIGHT */
    @TableField("entrance_position")
    private String entrancePosition;

    /** 电梯位置 */
    @TableField("elevator_position")
    private String elevatorPosition;

    /** 卫生间位置 */
    @TableField("restroom_position")
    private String restroomPosition;

    /** 场馆简介 */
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

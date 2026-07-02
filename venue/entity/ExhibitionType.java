package com.enterprise.exhibition.venue.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 展会类型实体类
 * 存储展会分类信息
 */
@Data
@TableName("exhibition_type")
public class ExhibitionType {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 类型名称 */
    private String name;

    /** 类型编码 */
    private String code;

    /** 图标 */
    private String icon;

    /** 标签颜色 */
    private String color;

    /** 排序 */
    @TableField("sort_order")
    private Integer sortOrder;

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

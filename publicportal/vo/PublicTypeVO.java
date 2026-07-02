package com.enterprise.exhibition.publicportal.vo;

import lombok.Data;

/**
 * 公开门户 - 展会类型 VO（精简版）
 *
 * 只暴露公众分类入口需要的最少字段：
 *  - id：用于跳转列表页时带 typeId 参数筛选
 *  - name：展示文字
 *  - color：标签颜色
 *  - icon：分类入口图标（如有）
 *
 * 不返回 sortOrder / createdTime 等内部字段
 */
@Data
public class PublicTypeVO {

    /** 类型 ID */
    private Long id;

    /** 类型名称（如"汽车电子"） */
    private String name;

    /** 标签颜色 */
    private String color;

    /** 图标（emoji 或图标 URL） */
    private String icon;
}

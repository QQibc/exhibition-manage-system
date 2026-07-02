package com.enterprise.exhibition.publicportal.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公开门户 - 展会列表卡片 VO
 *
 * 严格脱敏：只暴露面向大众观众的字段，
 * 不暴露价格、内部备注、审核状态、企业预约情况、可用展位精确数等敏感数据。
 */
@Data
public class PublicExhibitionListVO {

    /** 展会 ID */
    private Long id;

    /** 展会名称 */
    private String name;

    /** 展会地点（人类可读，如"上海国家会展中心"） */
    private String location;

    /** 城市（来自关联场馆，便于游客按城市筛选） */
    private String city;

    /** 展会类型名称（如"汽车展"，由 exhibition_type 关联） */
    private String typeName;

    /** 类型标签颜色（前端 tag 用） */
    private String typeColor;

    /** 封面图 / 轮播图 URL */
    private String bannerImage;

    /** 展会开始时间 */
    private LocalDateTime startTime;

    /** 展会结束时间 */
    private LocalDateTime endTime;

    /**
     * 公开门户语义化状态：
     *   UPCOMING  即将开展（未开始）
     *   ONGOING   正在进行（开始 <= 今天 <= 结束）
     *   FINISHED  已结束
     * 由后端按 startTime / endTime 实时计算，不依赖 exhibition.status 字段
     */
    private String publicStatus;

    /** 浏览量（PV，作为热度指标展示） */
    private Long viewCount;

    /** 现场实际参观人次（仅历史展会有意义，运营手填） */
    private Integer actualAttendance;
}

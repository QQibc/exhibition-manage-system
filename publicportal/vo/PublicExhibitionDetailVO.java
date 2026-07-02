package com.enterprise.exhibition.publicportal.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公开门户 - 展会详情 VO
 *
 * 在列表 VO 的基础上多带「能让游客做"是否到场"决策」的内容，
 * 但仍然不暴露价格、库存、企业列表等敏感字段。
 */
@Data
public class PublicExhibitionDetailVO {

    private Long id;

    private String name;

    /** 主办方名称（即场馆名） */
    private String venueName;

    /** 详细地点 */
    private String location;

    /** 城市 */
    private String city;

    /** 国家（仅国外展会有意义） */
    private String country;

    private String typeName;

    private String typeColor;

    private String bannerImage;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 公开语义化状态：UPCOMING / ONGOING / FINISHED */
    private String publicStatus;

    /** 展会简介 */
    private String description;

    /**
     * 看点列表（已切分成数组，前端直接 v-for 渲染）
     * 后端从 highlights 字段按换行符切分，省得前端再处理
     */
    private List<String> highlights;

    /** 浏览量（已 +1 后的最新值） */
    private Long viewCount;

    /** 现场实际参观人次（历史展会展示） */
    private Integer actualAttendance;
}

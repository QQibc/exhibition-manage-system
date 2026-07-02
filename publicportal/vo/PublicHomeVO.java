package com.enterprise.exhibition.publicportal.vo;

import lombok.Data;

import java.util.List;

/**
 * 公开门户 - 营销首页聚合 VO
 *
 * 一次接口调用返回首页所有需要的数据，避免前端串行发 5 个请求。
 *
 * 设计原则：
 *  - 同质数据复用 PublicExhibitionListVO，前端只用一套卡片组件即可全部渲染
 *  - 统计数据扁平化在 stats 字段下，便于前端做"滚动数字"动效
 *  - 类型列表用精简的 PublicTypeVO（不含敏感字段）
 */
@Data
public class PublicHomeVO {

    /**
     * 精选 / Hero 轮播展会
     * 取未结束、按 view_count 降序前 N 场（最热门的）
     * 前端做大图轮播展示
     */
    private List<PublicExhibitionListVO> featured;

    /**
     * 即将开展（按 startTime 升序）
     * 通常前 6 场，前端做横向滚动卡片 + 倒计时徽标
     */
    private List<PublicExhibitionListVO> upcoming;

    /**
     * 正在进行中（按 startTime 升序）
     * 通常前 4 场，前端用绿色脉冲徽标提醒"现场感"
     */
    private List<PublicExhibitionListVO> ongoing;

    /**
     * 历史回顾（按 actual_attendance 降序）
     * 通常前 8 场，前端用网格墙展示，带"X 万人次到场"徽标
     * 给企业方看的招商背书：平台已成功办过这么多场展会
     */
    private List<PublicExhibitionListVO> finished;

    /**
     * 全站统计（用于首页"数据墙"滚动数字）
     */
    private PublicHomeStatsVO stats;

    /**
     * 全部展会类型（分类入口用）
     */
    private List<PublicTypeVO> types;
}

package com.enterprise.exhibition.publicportal.vo;

import lombok.Data;

/**
 * 公开门户 - 首页统计数据 VO
 *
 * 用于"数据墙"区块的滚动数字动效，给访客直观的平台规模感
 * 也是给企业方看的招商证据：累计办过 X 场、覆盖 X 家企业、X 万人次到场
 */
@Data
public class PublicHomeStatsVO {

    /** 累计举办展会数（exhibition 表去除软删后的总数） */
    private Long totalExhibitions;

    /** 累计参展企业数（enterprise 表去除软删后的总数） */
    private Long totalEnterprises;

    /** 累计到场观众人次（所有历史展会 actual_attendance 求和） */
    private Long totalAttendance;

    /** 覆盖城市数（去重 venue.city） */
    private Long totalCities;
}

package com.enterprise.exhibition.exhibition.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 展会实体类
 * 存储展会基本信息，包括场馆关联、类型分类、报名状态等
 */
@Data
@TableName("exhibition")
public class Exhibition {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 展会名称 */
    private String name;

    /** 展会地点 */
    private String location;

    /** 展会类型（国内展会/国外展会） */
    private String type;

    /** 关联场馆ID */
    @TableField("venue_id")
    private Long venueId;

    /** 展会类型ID（智驾电子/低空飞行等） */
    @TableField("type_id")
    private Long typeId;

    /** 目标面积 */
    @TableField("target_area")
    private String targetArea;

    /** 目标收款金额 */
    @TableField("target_amount")
    private String targetAmount;

    /** 展会开始时间 */
    @TableField("start_time")
    private LocalDateTime startTime;

    /** 展会结束时间 */
    @TableField("end_time")
    private LocalDateTime endTime;

    /** 展会状态 */
    private String status;

    /** 轮播图/封面图 */
    @TableField("banner_image")
    private String bannerImage;

    /** 报名状态：OPEN-开放报名/CLOSED-已截止/ENDED-已结束 */
    @TableField("registration_status")
    private String registrationStatus;

    /** 报名截止日期 */
    @TableField("registration_deadline")
    private LocalDate registrationDeadline;

    /** 总展位数 */
    @TableField("booth_count")
    private Integer boothCount;

    /** 可用展位数 */
    @TableField("available_booth_count")
    private Integer availableBoothCount;

    /** 备注（仅后台内部可见，不公开展示） */
    private String remark;

    /**
     * 公网简介（公开门户详情页「关于本届展会」展示）
     * 与 remark 解耦：remark 是后台备注，description 是面向访客的对外简介
     */
    private String description;

    /**
     * 浏览量（公开门户详情页累计 PV）
     * 仅由 public 模块计数 +1，管理端只读展示
     */
    @TableField("view_count")
    private Long viewCount;

    /**
     * 现场实际参观人次（运营手填）
     * 历史展会卡片用它做「X 万人次到场」徽标，作为对外的流量证明
     */
    @TableField("actual_attendance")
    private Integer actualAttendance;

    /**
     * 展会看点（运营手填，换行分隔）
     * 例："300+ 品牌齐聚\n50 款新车全球首发\n现场试驾抽奖"
     * 公开详情页竖向列表渲染，承担"种草"职能
     */
    private String highlights;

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

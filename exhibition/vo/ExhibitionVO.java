package com.enterprise.exhibition.exhibition.vo;

import com.enterprise.exhibition.participation.vo.ParticipationVO;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ExhibitionVO {

    private Long id;

    private String name;

    private String location;

    private String type;

    private String targetArea;

    private String targetAmount;

    private java.time.LocalDateTime startTime;

    private java.time.LocalDateTime endTime;

    private String status;

    private String statusText;

    /** 后台备注（仅内部可见） */
    private String remark;

    /** 公网简介（公开门户详情页展示，与 remark 解耦） */
    private String description;

    /** 展会看点（运营手填，多条用换行/分号/逗号分隔） */
    private String highlights;

    /** 现场参观人次（展会结束后录入） */
    private Integer actualAttendance;

    /** 浏览量（公网详情页累计 PV，只读） */
    private Long viewCount;

    /** 关联场馆ID */
    private Long venueId;

    /** 场馆名称 */
    private String venueName;

    /** 展会类型ID */
    private Long typeId;

    /** 展会类型名称 */
    private String typeName;

    /** 轮播图地址 */
    private String bannerImage;

    /** 报名状态：OPEN/CLOSED/ENDED */
    private String registrationStatus;

    /** 报名截止日期 */
    private String registrationDeadline;

    /** 总展位数 */
    private Integer boothCount;

    /** 可用展位数 */
    private Integer availableBoothCount;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;

    // 历史展会统计信息
    private Integer totalEnterprises;    // 参展企业总数
    private Double totalArea;            // 总展位面积
    private Double totalRevenue;         // 总收款金额
    
    // 参展企业详情列表（仅历史展会详情时使用）
    private List<ParticipationVO> participations;
}

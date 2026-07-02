package com.enterprise.exhibition.venue.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 预约记录视图对象
 */
@Data
public class ReservationVO {

    /** 展会展位ID */
    private Long id;

    /** 展会ID */
    private Long exhibitionId;

    /** 展会名称 */
    private String exhibitionName;

    /** 展会地点 */
    private String exhibitionLocation;

    /** 展会开始时间 */
    private LocalDateTime exhibitionStartTime;

    /** 展会类型（国内/国外） */
    private String exhibitionType;

    /** 展位ID */
    private Long boothId;

    /** 展位编号 */
    private String boothNo;

    /** 展位类型 */
    private String boothType;

    /** 展位类型名称 */
    private String boothTypeName;

    /** 展位面积 */
    private BigDecimal boothArea;

    /** 展位价格 */
    private BigDecimal price;

    /** 预约状态 */
    private String status;

    /** 状态名称 */
    private String statusName;

    /** 企业用户ID */
    private Long enterpriseId;

    /** 企业名称 */
    private String enterpriseName;

    /** 联系人 */
    private String contactPerson;

    /** 联系电话 */
    private String contactPhone;

    /** 预约时间 */
    private LocalDateTime reservedTime;

    /** 确认时间 */
    private LocalDateTime confirmedTime;

    /** 拒绝原因 */
    private String rejectReason;

    /** 场馆名称 */
    private String venueName;

    /** 收款状态（DEPOSIT_RECEIVED/COMPLETED） */
    private String paymentStatus;

    /**
     * 获取展位类型名称
     */
    public String getBoothTypeName() {
        if (boothType == null) return "";
        switch (boothType) {
            case "GOLDEN": return "黄金位";
            case "CORNER": return "角位";
            case "NORMAL": return "普通位";
            default: return boothType;
        }
    }

    /**
     * 获取状态名称
     */
    public String getStatusName() {
        if (status == null) return "";
        switch (status) {
            case "AVAILABLE": return "可预约";
            case "RESERVED": return "待审核";
            case "SOLD": return "已确认";
            case "REJECTED": return "已拒绝";
            case "CANCELLED": return "已取消";
            default: return status;
        }
    }
}

package com.enterprise.exhibition.venue.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 展位视图对象
 * 包含展位基本信息和预约状态
 */
@Data
public class BoothVO {

    /** 展位ID */
    private Long id;

    /** 所属场馆ID */
    private Long venueId;

    /** 展位编号，如A01 */
    private String boothNo;

    /** 楼层 */
    private Integer floor;

    /** 行号 */
    private Integer rowNum;

    /** 列号 */
    private Integer colNum;

    /** 展位类型：GOLDEN-黄金位/NORMAL-普通位/CORNER-角位 */
    private String boothType;

    /** 展位类型名称 */
    private String boothTypeName;

    /** 面积（平方米） */
    private BigDecimal area;

    /** 基础价格（元） */
    private BigDecimal basePrice;

    /** 本次展会实际价格 */
    private BigDecimal price;

    /** 是否靠近入口 */
    private Boolean nearEntrance;

    /** 是否靠近电梯 */
    private Boolean nearElevator;

    /** 是否靠近卫生间 */
    private Boolean nearRestroom;

    /** 展位描述 */
    private String description;

    // ========== 展会展位状态信息 ==========

    /** 展会展位状态ID */
    private Long exhibitionBoothId;

    /** 状态：AVAILABLE-可预约/RESERVED-已预约待审核/SOLD-已售出 */
    private String status;

    /** 状态名称 */
    private String statusName;

    /** 预约企业名称 */
    private String enterpriseName;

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
        if (status == null) return "可预约";
        switch (status) {
            case "AVAILABLE": return "可预约";
            case "RESERVED": return "已预约";
            case "SOLD": return "已售出";
            default: return status;
        }
    }
}

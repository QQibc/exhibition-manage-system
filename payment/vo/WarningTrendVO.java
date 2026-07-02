package com.enterprise.exhibition.payment.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 预警趋势数据VO
 */
@Data
public class WarningTrendVO {

    /** 日期 */
    private LocalDate date;

    /** 日期字符串（用于前端展示） */
    private String dateStr;

    /** 高风险数量 */
    private Integer highRiskCount;

    /** 中风险数量 */
    private Integer mediumRiskCount;

    /** 低风险数量 */
    private Integer lowRiskCount;

    /** 总预警数量 */
    private Integer totalCount;

    /** 待收金额 */
    private BigDecimal pendingAmount;
}

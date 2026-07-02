package com.enterprise.exhibition.payment.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 收款预警统计VO
 * 用于工作台展示预警概览
 */
@Data
public class PaymentWarningStatsVO {

    /**
     * 高风险收款数量
     */
    private Integer highRiskCount;

    /**
     * 中风险收款数量
     */
    private Integer mediumRiskCount;

    /**
     * 低风险收款数量
     */
    private Integer lowRiskCount;

    /**
     * 总待收金额
     */
    private BigDecimal totalPendingAmount;

    /**
     * 高风险待收金额
     */
    private BigDecimal highRiskPendingAmount;

    /**
     * 预警列表（前5条高风险）
     */
    private List<PaymentWarningVO> topWarnings;
}

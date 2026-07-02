package com.enterprise.exhibition.payment.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 收款预警信息VO
 * 用于展示需要关注的收款风险项
 */
@Data
public class PaymentWarningVO {

    /**
     * 收款记录ID
     */
    private Long id;

    /**
     * 企业名称
     */
    private String enterpriseName;

    /**
     * 展会名称
     */
    private String exhibitionName;

    /**
     * 应收金额
     */
    private BigDecimal receivableAmount;

    /**
     * 已收金额
     */
    private BigDecimal receivedAmount;

    /**
     * 待收金额
     */
    private BigDecimal pendingAmount;

    /**
     * 完成率
     */
    private Integer completionRate;

    /**
     * 收款状态
     */
    private String paymentStatus;

    /**
     * 预警级别：HIGH-高风险, MEDIUM-中风险, LOW-低风险
     */
    private String warningLevel;

    /**
     * 预警原因
     */
    private String warningReason;

    /**
     * 建议催款话术
     */
    private String suggestedScript;

    /**
     * 拖延天数（基于创建时间计算）
     */
    private Integer delayDays;
}

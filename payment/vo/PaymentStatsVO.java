package com.enterprise.exhibition.payment.vo;

import lombok.Data;

/**
 * 收款统计VO
 */
@Data
public class PaymentStatsVO {
    
    /**
     * 待收款项数量
     */
    private Long pendingCount;
    
    /**
     * 待收款项总金额
     */
    private String pendingAmount;
    
    /**
     * 已完成收款数量
     */
    private Long completedCount;
    
    /**
     * 已完成收款总金额
     */
    private String completedAmount;
    
    /**
     * 总收款项数量
     */
    private Long totalCount;
    
    /**
     * 总收款金额
     */
    private String totalAmount;
}

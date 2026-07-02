package com.enterprise.exhibition.payment.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PaymentVO {

    private Long id;

    private String enterpriseName;

    private String exhibitionName;

    private String receivableAmount;

    private String receivedAmount;

    private Integer completionRate;

    private String paymentStatus;

    private String paymentStatusText;

    private String remark;

    private LocalDateTime createdTime;

    private LocalDateTime updatedTime;
}

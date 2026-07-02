package com.enterprise.exhibition.payment.dto;

import lombok.Data;

@Data
public class PaymentPageQueryDTO {

    private Integer current = 1;

    private Integer size = 10;

    private String enterpriseName;

    private String paymentStatus;
}

package com.enterprise.exhibition.payment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PaymentStatusDTO {

    @NotBlank(message = "收款状态不能为空")
    private String paymentStatus;
}

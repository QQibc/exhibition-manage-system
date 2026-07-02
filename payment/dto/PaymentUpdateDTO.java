package com.enterprise.exhibition.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PaymentUpdateDTO {

    @NotNull(message = "收款记录ID不能为空")
    private Long id;

    @NotBlank(message = "企业名称不能为空")
    private String enterpriseName;

    @NotBlank(message = "展会名称不能为空")
    private String exhibitionName;

    @NotNull(message = "应收金额不能为空")
    private BigDecimal receivableAmount;

    @NotNull(message = "已收金额不能为空")
    private BigDecimal receivedAmount;

    @NotBlank(message = "收款状态不能为空")
    private String paymentStatus;

    private String remark;
}

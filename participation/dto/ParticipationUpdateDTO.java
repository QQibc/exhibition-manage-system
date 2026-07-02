package com.enterprise.exhibition.participation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ParticipationUpdateDTO {

    @NotNull(message = "参展记录ID不能为空")
    private Long id;

    @NotBlank(message = "企业名称不能为空")
    private String enterpriseName;

    @NotBlank(message = "展会名称不能为空")
    private String exhibitionName;

    private String boothArea;

    private String receivedAmount;

    private String paymentStatus;

    @NotBlank(message = "参展状态不能为空")
    private String status;

    private String remark;
}

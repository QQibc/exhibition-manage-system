package com.enterprise.exhibition.participation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ParticipationSaveDTO {

    @NotBlank(message = "企业名称不能为空")
    private String enterpriseName;

    @NotBlank(message = "展会名称不能为空")
    private String exhibitionName;

    private String boothArea;

    private String receivedAmount;

    // private String actualReceivedAmount; // 临时注释，等数据库字段确认后再启用

    private String paymentStatus;

    @NotBlank(message = "参展状态不能为空")
    private String status;

    private String remark;
}

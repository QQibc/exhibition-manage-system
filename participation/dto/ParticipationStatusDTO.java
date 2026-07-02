package com.enterprise.exhibition.participation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ParticipationStatusDTO {

    @NotBlank(message = "参展状态不能为空")
    private String status;
}

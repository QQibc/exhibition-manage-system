package com.enterprise.exhibition.exhibition.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ExhibitionStatusDTO {

    @NotBlank(message = "展会状态不能为空")
    private String status;
}

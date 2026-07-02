package com.enterprise.exhibition.enterprise.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class EnterpriseSaveDTO {

    @NotBlank(message = "企业名称不能为空")
    private String name;

    private String type;

    private String region;

    private String address;

    private String contactPerson;

    private String phone;

    private String email;

    private String logo;

    @NotBlank(message = "合作状态不能为空")
    private String status;

    private String remark;
}

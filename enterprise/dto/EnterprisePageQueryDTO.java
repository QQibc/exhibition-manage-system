package com.enterprise.exhibition.enterprise.dto;

import lombok.Data;

@Data
public class EnterprisePageQueryDTO {

    private Integer current = 1;

    private Integer size = 10;

    private String keyword;

    private String region;

    private String status;
}
